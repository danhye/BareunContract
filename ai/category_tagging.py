import re
import json
import asyncio
from openai import AsyncOpenAI


def parse_contract_text(raw_text):
    parsed_data = []
    pattern = re.compile(r"<<<CID:(.*?) \| (.*?)>>>(.*?)<<<END-CID>>>", re.DOTALL)
    matches = pattern.findall(raw_text)
    
    circle_map = {chr(0x2460 + i): str(i + 1) for i in range(20)}
    
    for cid, title, content in matches:
        norm_title = title.strip()
        for char, num in circle_map.items():
            norm_title = norm_title.replace(char, num)

        article_key = "".join(re.findall(r'\d+', norm_title))
        
        clean_content = re.sub(r"\[PAGE.*?\]|\[TABLE.*?\]|\"", "", content).strip()

        parsed_data.append({
            "cid": cid.strip() if cid else "Unknown_CID",
            "article": article_key,
            "content": clean_content,
            "categories": [], # GPT 결과가 들어갈 자리
        })
    return parsed_data

async def get_categories_from_gpt(contents_list, client):
    if not contents_list:
        return []

    numbered_contents = [f"#{i}: {content}" for i, content in enumerate(contents_list)]
    
    system_prompt = """
    당신은 가맹계약서 분류 전문가입니다. 제공된 조항의 핵심 주제를 파악해 태그를 부여하세요.
    반드시 JSON 형식으로 답변해야 합니다.

    [Few-shot Examples - 이 기준에 따라 분류하세요]
    - 조항: "가맹점사업자는 가맹본부의 승인을 얻어 영업을 양도할 수 있다." -> ["transfer"]
    - 조항: "가맹점사업자는 주 5일 이상 개장하여야 하고 임의로 휴업할 수 없다." -> ["hours"]
    - 조항: "본사가 지정하는 전용 물품을 본사로부터만 공급받아야 한다." -> ["essential"]
    - 조항: "계약을 위반할 경우 손해배상금으로 1,000만원을 지급한다." -> ["penalty"]
    - 조항: "본 계약의 유효기간은 체결일로부터 2년으로 한다." -> ["normal"]

    [분류 가이드라인 - 우선순위]
    1. transfer: 양도, 임대, 상속, 명의변경
    2. hours: 영업시간, 휴무일, 영업일수 강제
    3. penalty: 위약금, 손해배상, 연체료
    4. termination: 계약해지, 해제, 종료, 갱신거절
    5. essential: 필수물품, 구입강제, 공급처 지정
    6. interior: 인테리어, 리모델링, 점포환경개선
    7. ad_promo: 광고비, 판촉비 분담
    8. territory: 영업지역 보호, 인근출점 금지
    9. non_compete: 경업금지, 영업비밀
    10. false_info: 정보공개서, 허위과장 정보
    
    [주의사항]
    - 조항당 **가장 핵심적인 태그 하나**만 선택하세요. (진짜 복합적인 경우에만 2개)
    - 특별한 주제가 없는 일반적인 의무/절차 설명은 무조건 ["normal"]로 분류하세요.
    - 입력된 조항의 개수와 순서를 절대로 바꾸지 마세요.
    - '원·부재료', '상품 공급', '검수' 단어가 나오면 우선적으로 ["essential"]을 검토하세요.
    - '손해배상을 청구할 수 없다' 혹은 '책임이 있다'처럼 책임 소재를 다루면 ["penalty"]를 추가하세요.

    [Output Format]
    {"categories_batch": [[tag1], [tag2], ...]}
    """

    try:
        response = await client.chat.completions.create(
            model="gpt-5.2",
            messages=[
                {"role": "system", "content": system_prompt},
                {"role": "user", "content": json.dumps(numbered_contents, ensure_ascii=False)}
            ],
            response_format={"type": "json_object"},
            temperature=0
        )
        
        res_data = json.loads(response.choices[0].message.content)
        result = res_data.get("categories_batch", [])
        
        if len(result) != len(contents_list):
            return [["normal"]] * len(contents_list)
            
        return result

    except Exception as e:
        return [["normal"]] * len(contents_list)

async def process_contract_and_tag(raw_text, api_key):
    if not api_key: return []
    client = AsyncOpenAI(api_key=api_key, base_url="https://gms.ssafy.io/gmsapi/api.openai.com/v1/")
    full_data = parse_contract_text(raw_text)
    
    BATCH_SIZE = 5
    sem = asyncio.Semaphore(5)

    async def limited_request(batch_contents):
        async with sem:
            return await get_categories_from_gpt(batch_contents, client)

    tasks = []
    for i in range(0, len(full_data), BATCH_SIZE):
        batch = full_data[i : i + BATCH_SIZE]
        tasks.append(limited_request([item['content'] for item in batch]))

    all_results = await asyncio.gather(*tasks)
    
    flattened_results = [res for sublist in all_results for res in sublist]
    for i, item in enumerate(full_data):
        item['categories'] = flattened_results[i] if i < len(flattened_results) else ["normal"]

    return full_data