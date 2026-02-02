# ai/rag_output.py

import json
from openai import OpenAI 
from qdrant_client import models

# DB 모듈 import
try:
    from database import client as qdrant_client, get_embedding, COLLECTION_NAME
    from toxic import TOXIC_TAGS
except ImportError:
    print("❌ [Import Error] database.py 또는 toxic.py 누락")
    TOXIC_TAGS = {}

async def search_with_tag_filter(user_text, tag_key):
    try:
        query_vector = await get_embedding(user_text)
        if not query_vector: return None

        rag_filter = models.Filter(
            must=[models.FieldCondition(key="category", match=models.MatchValue(value=tag_key))]
        )
        search_result = qdrant_client.search(
            collection_name=COLLECTION_NAME,
            query_vector=query_vector,
            query_filter=rag_filter,
            limit=1
        )
        if search_result: return search_result[0].payload
        return None
    except Exception:
        return None

async def analyze_contract_with_rag(input_chunks, api_key):
    print("🚀 [RAG Step] 2단계: 검색 및 최종 분석 시작")
    analyzed_results = []

    if not api_key:
        return {"error": "API Key Missing"}
        
    client = OpenAI(
        api_key=api_key,
        base_url="https://gms.ssafy.io/gmsapi/api.openai.com/v1/"
    )
    
    # -------------------------------------------------------
    # 1. 태그 매칭 및 검색 (Loop)
    # -------------------------------------------------------
    try:
        valid_keys = set(TOXIC_TAGS.keys())
        for idx, chunk in enumerate(input_chunks):
            raw_cats = chunk.get("categories", [])
            if isinstance(raw_cats, list): cats_set = set(raw_cats)
            elif isinstance(raw_cats, str): cats_set = set([c.strip() for c in raw_cats.split(",") if c.strip()])
            else: cats_set = set()

            valid_intersection = cats_set.intersection(valid_keys)
            
            if valid_intersection:
                target_tag = list(valid_intersection)[0]
                tag_info = TOXIC_TAGS[target_tag]
                
                print(f"   🔎 검색 중... [{idx}번] {target_tag}")
                rag_data = await search_with_tag_filter(chunk["content"], target_tag)
                
                standard_text = rag_data.get("text", "") if rag_data else "관련 비교 데이터 없음"
                ref_info = f"(출처: {rag_data.get('reference', 'DB')})" if rag_data else ""

                analyzed_results.append({
                    "cid": chunk.get("cid", f"chk-{idx}"),
                    "tag": target_tag,
                    "tagName": tag_info["name"],
                    "user_clause": chunk["content"],
                    "standard_clause": f"{standard_text} {ref_info}",
                    "legal_basis": tag_info["description"]
                })

    except Exception as e:
        print(f"❌ [Loop Error] 검색 중 에러: {e}")

    if not analyzed_results:
        print("⚠️ 발견된 독소조항이 없습니다.")
        return {"results": [], "finalChecklist": []}

    print(f"✅ [RAG Step] 총 {len(analyzed_results)}개 항목을 분석 요청합니다.")

    # -------------------------------------------------------
    # 2. 최종 리포트 생성 (프롬프트 대폭 수정!)
    # -------------------------------------------------------
    
    # ★ 핵심 수정 1: AI에게 보내는 데이터에 cid, tagName 포함
    minimized_data = []
    for item in analyzed_results:
        minimized_data.append({
            "cid": item["cid"],        # ID 그대로 토스
            "tag": item["tag"],        # 태그 코드
            "tagName": item["tagName"],# 태그 이름
            "clause": item["user_clause"][:300], 
            "standard": item["standard_clause"][:300]
        })

    user_data_str = json.dumps(minimized_data, ensure_ascii=False)

    # ★ 핵심 수정 2: 시스템 프롬프트에 '출력 양식'을 못박음
    system_prompt = """
    당신은 가맹사업법 전문 변호사 AI입니다.
    사용자가 제공한 계약 조항 리스트를 분석하여, 아래 JSON 스키마에 맞춰 응답하세요.
    다른 설명은 생략하고 오직 JSON 데이터만 반환하세요.

    [필수 출력 포맷]
    {
      "results": [
        {
          "cid": "전달받은 cid 그대로 반환",
          "tag": "전달받은 tag 그대로 반환",
          "tagName": "전달받은 tagName 그대로 반환",
          "aiAnalysis": "해당 조항의 문제점과 법적 위반 소지를 2~3문장으로 요약 분석",
          "negotiationScript": "가맹점주가 본사에 수정 요청할 때 사용할 구체적이고 정중한 협상 멘트 (1문장)",
          "checkItem": "협상 시 반드시 확인해야 할 체크 포인트 (단답형)"
        }
      ],
      "finalChecklist": [
        {
          "title": "가장 중요한 핵심 체크리스트 제목 (Top 3 선정)",
          "content": "구체적인 행동 지침 또는 확인해야 할 내용"
        }
      ]
    }
    """

    try:
        print(f"⏳ [Final Step] LLM 호출 중... (Model: gpt-5-mini)")
        
        response = client.chat.completions.create(
            model="gpt-5-mini",
            messages=[
                {"role": "system", "content": system_prompt},
                {"role": "user", "content": f"다음 계약 조항 데이터를 분석해줘:\n{user_data_str}"}
            ],
            response_format={"type": "json_object"}
        )
        
        ai_content = response.choices[0].message.content
        print("🎉 [Final Step] 성공! (원하는 포맷 적용됨)")
        return json.loads(ai_content)

    except Exception as e:
        print(f"❌ [Final Step Error] LLM 호출 실패: {e}")
        # 실패 시 Fallback (최소한 포맷은 맞춰서 반환)
        fallback_results = []
        for res in analyzed_results:
            fallback_results.append({
                "cid": res["cid"],
                "tag": res["tag"],
                "tagName": res["tagName"],
                "aiAnalysis": "서버 연결 지연으로 상세 분석을 불러오지 못했습니다.",
                "negotiationScript": "서버 연결 후 다시 시도해주세요.",
                "checkItem": "재확인 필요"
            })
            
        return {
            "results": fallback_results,
            "finalChecklist": [{"title": "시스템 오류", "content": "AI 분석을 완료하지 못했습니다."}]
        }

