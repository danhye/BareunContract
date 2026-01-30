# ai/contract_analyzer.py
import json
import httpx # requests 삭제
from qdrant_client import models
from database import client, get_embedding, COLLECTION_NAME
from toxic import TOXIC_TAGS


# ==========================================
# 1. RAG 검색 (Async 적용)
# ==========================================
async def search_with_tag_filter(user_text, tag_key):
    """
    [RAG 핵심] 
    1. 사용자의 문장을 벡터화
    2. DB의 'category' 필드가 tag_key와 일치하는 데이터 중에서만 유사도 검색
    """
    # [수정 1] get_embedding은 async 함수이므로 await 필수!
    query_vector = await get_embedding(user_text)
    
    if not query_vector:
        return None

    rag_filter = models.Filter(
        must=[
            models.FieldCondition(
                key="category", 
                match=models.MatchValue(value=tag_key)
            )
        ]
    )

    try:
        # Qdrant 검색 (동기 클라이언트 사용 중이라 await 없음, 정상)
        search_result = client.search(
            collection_name=COLLECTION_NAME,
            query_vector=query_vector,
            query_filter=rag_filter,
            limit=1 
        )
        
        if search_result:
            return search_result[0].payload
        return None
        
    except Exception as e:
        print(f"Search Error: {e}")
        return None

# ==========================================
# 2. 메인 분석 로직 (Async 적용)
# ==========================================
async def analyze_contract_with_rag(input_chunks, api_key):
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
            
            # [수정 2] async 함수 호출 시 await 필수! (아까 에러 원인)
            rag_data = await search_with_tag_filter(chunk["content"], target_tag)
            
            standard_text = "관련 비교 데이터를 찾지 못했습니다."
            ref_info = ""

            if rag_data:
                standard_text = rag_data.get("text", "")
                ref_info = f"(출처: {rag_data.get('reference', 'DB')})"

            # 결과 저장
            analyzed_results.append({
                "cid": chunk["cid"],
                "tag": target_tag,
                "tagName": tag_info["name"],
                "user_clause": chunk["content"],
                "standard_clause": f"{standard_text} {ref_info}", 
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

    user_data_str = json.dumps(analyzed_results, ensure_ascii=False, indent=2)

    url = "https://gms.ssafy.io/gmsapi/api.openai.com/v1/chat/completions"
    
    headers = {
        "Content-Type": "application/json",
        "Authorization": f"Bearer {api_key}"
    }
    
    payload = {
        "model": "gpt-5-mini", 
        "messages": [
            {
                "role": "developer", 
                "content": system_prompt
            },
            {
                "role": "user",
                "content": f"다음 계약 조항들을 분석해줘:\n{user_data_str}"
            }
        ]
    }

    try:
        async with httpx.AsyncClient() as client:
            response = await client.post(url, headers=headers, json=payload, timeout=1200.0)
            response.raise_for_status() 
            
            response_json = response.json()
            ai_content = response_json['choices'][0]['message']['content']
            
            if ai_content.strip().startswith("```json"):
                ai_content = ai_content.strip().replace("```json", "").replace("```", "")
            
            return json.loads(ai_content)

    # [수정 3] requests 에러가 아니라 httpx 에러를 잡아야 함
    except httpx.HTTPStatusError as err:
        print(f" HTTP 에러 발생: {err}")
        # err.response.text 로 에러 내용 확인 가능
        return {"error": f"API 호출 실패 ({err.response.status_code})", "details": err.response.text}
        
    except Exception as e:
        print(f"API 호출 중 에러 발생: {e}")
        return {"error": str(e)}