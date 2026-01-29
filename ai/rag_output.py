# ai/contract_analyzer.py
import json
import requests
from qdrant_client import models
from database import client, get_embedding, COLLECTION_NAME
from toxic import TOXIC_TAGS

def search_with_tag_filter(user_text, tag_key):
    """
    [RAG 핵심] 
    1. 사용자의 문장을 벡터화
    2. DB의 'category' 필드가 tag_key와 일치하는 데이터 중에서만 유사도 검색
    """
    query_vector = get_embedding(user_text)
    if not query_vector:
        return None

    # ★ 필터링 조건 생성
    # DB의 payload["category"] 리스트 안에 tag_key가 포함되어 있는지 확인
    rag_filter = models.Filter(
        must=[
            models.FieldCondition(
                key="category", 
                match=models.MatchValue(value=tag_key)
            )
        ]
    )

    try:
        search_result = client.search(
            collection_name=COLLECTION_NAME,
            query_vector=query_vector,
            query_filter=rag_filter, # 필터 적용!
            limit=1 # 가장 유사한 1건만
        )
        
        if search_result:
            return search_result[0].payload
        return None
        
    except Exception as e:
        print(f"Search Error: {e}")
        return None

def analyze_contract_with_rag(input_chunks, api_key):
    """
    메인 분석 로직
    """
    analyzed_results = []
    valid_keys = set(TOXIC_TAGS.keys())
    
    for chunk in input_chunks:
        # 태그 추출
        current_cats = set(chunk.get("categories", []))
        valid_intersection = current_cats.intersection(valid_keys)

        if valid_intersection:
            target_tag = list(valid_intersection)[0] # 첫 번째 태그 기준
            tag_info = TOXIC_TAGS[target_tag]
            
            # 1. ★ RAG 검색 (태그 필터링 적용)
            rag_data = search_with_tag_filter(chunk["content"], target_tag)
            
            standard_text = "관련 비교 데이터를 찾지 못했습니다."
            ref_info = ""

            if rag_data:
                standard_text = rag_data.get("text", "")
                ref_info = f"(출처: {rag_data.get('reference', 'DB')})"

            # 2. 결과 저장
            analyzed_results.append({
                "cid": chunk["cid"],
                "tag": target_tag,
                "tagName": tag_info["name"],
                "user_clause": chunk["content"],
                "standard_clause": f"{standard_text} {ref_info}", # 표준 내용 + 출처
                "legal_basis": tag_info["description"]
            })

    if not analyzed_results:
        return {"results": [], "finalChecklist": []}

    system_prompt = """
    당신은 대한민국 가맹사업법 전문 AI 변호사입니다. 
    제공된 데이터를 분석하여 **반드시 아래의 JSON 포맷을 정확히 준수**하여 응답하십시오.
    
    [제약 사항]
    1. 마크다운(```json)이나 서론/결론 텍스트를 절대 포함하지 말고 오직 JSON만 출력하세요.
    2. 같은 문장을 반복하지 말고 간결하고 명확하게 작성하세요.
    3. 결과는 반드시 'results' 리스트와 'finalChecklist' 리스트를 포함해야 합니다.

    [출력해야 할 JSON 포맷 예시]
    {
      "results": [
        {
          "cid": "입력된 cid 그대로 사용",
          "tag": "입력된 tag 그대로 사용",
          "tagName": "입력된 tagName 그대로 사용",
          "aiAnalysis": "표준 조항과 비교하여 위법성을 지적하는 3~4문장의 분석 (법적 근거 포함)",
          "negotiationScript": "점주가 본사에 그대로 말할 수 있는 정중하고 논리적인 협상 멘트 (2~3문장)",
          "checkItem": "계약 전 확인해야 할 핵심 포인트 1줄 요약"
        }
      ],
      "finalChecklist": [
        {
          "title": "분석된 내용 중 가장 중요한 위험 요소 제목 (3개 이내)",
          "content": "해당 위험 요소에 대한 요약 설명"
        }
      ]
    }
    """

    # 분석된 데이터를 JSON 문자열로 변환 (LLM 입력용)
    user_data_str = json.dumps(analyzed_results, ensure_ascii=False, indent=2)

    url = "https://gms.ssafy.io/gmsapi/api.openai.com/v1/chat/completions"
    
    headers = {
        "Content-Type": "application/json",
        "Authorization": f"Bearer {api_key}"
    }
    
    payload = {
        "model": "gpt-5-mini",  # ★ 사용자 확인: 정확한 모델명
        "messages": [
            {
                "role": "developer", # ★ 사용자 확인: system 대신 developer 사용
                "content": system_prompt
            },
            {
                "role": "user",
                "content": f"다음 계약 조항들을 분석해줘:\n{user_data_str}"
            }
        ]
        # 주의: Curl 예시에 없던 temperature 같은 설정은 제거했습니다. (400 에러 원인 가능성 차단)
    }

    try:
        response = requests.post(url, headers=headers, json=payload)
        response.raise_for_status() # 400 에러가 나면 여기서 걸림
        
        response_json = response.json()
        ai_content = response_json['choices'][0]['message']['content']
        
        # 마크다운 제거
        if ai_content.strip().startswith("```json"):
            ai_content = ai_content.strip().replace("```json", "").replace("```", "")
        
        return json.loads(ai_content)

    except requests.exceptions.HTTPError as err:
        # 에러가 발생하면 서버가 보낸 구체적인 메시지를 출력해서 원인을 찾기 쉽게 함
        print(f" HTTP 에러 발생: {err}")
        if response.content:
            print(f"📩 서버 응답 내용: {response.content.decode('utf-8')}")
        return {"error": f"API 호출 실패 ({response.status_code})", "details": response.text}
        
    except Exception as e:
        print(f"API 호출 중 에러 발생: {e}")
        return {"error": str(e)}