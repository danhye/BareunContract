import json
import os
import asyncio
from openai import OpenAI, AsyncOpenAI
from qdrant_client import models

# DB 모듈 import
try:
    from database import client as qdrant_client, get_embedding, COLLECTION_NAME
    from toxic import TOXIC_TAGS
except ImportError:
    print("❌ [Import Error] database.py 또는 toxic.py 누락")
    TOXIC_TAGS = {}

# --------------------------------------------
# 전역 설정 및 캐시 (기존 유지)
# --------------------------------------------
_RAG_CACHE = {}
_EMBED_CACHE = {}
_CACHE_MAX = int(os.getenv("RAG_CACHE_MAX", "1000"))
_MAX_RESULTS = int(os.getenv("MAX_TOXIC_RESULTS", "0"))

def _cache_set(cache, key, value):
    if len(cache) >= _CACHE_MAX:
        cache.clear()
    cache[key] = value

# --------------------------------------------
# [핵심 변경] 하이브리드 검색 (Local 로직 이식 + Async 변환)
# --------------------------------------------
async def search_hybrid(user_text, tag_key):
    try:
        # 캐시 확인
        cache_key = (tag_key, user_text)
        if cache_key in _RAG_CACHE:
            return _RAG_CACHE[cache_key]

        # 1. 태그 정보 가져오기
        tag_info = TOXIC_TAGS.get(tag_key, {})
        tag_name = tag_info.get("name", "")
        tag_desc = tag_info.get("description", "")

        # 2. [쿼리 확장] 편향 제거 및 법률 문맥 추가
        expanded_query = f"""
        [검토 대상 계약 조항]
        {user_text}

        [관련 법적 주제: {tag_name}]
        이 조항이 다음의 불공정 거래 행위 유형에 해당하는지 법적 검토가 필요함:
        "{tag_desc}"
        
        위 내용과 관련된 법령이나 판례를 찾기 위한 검색 쿼리.
        """
        
        
        
        # 임베딩 생성 (Async 캐싱 적용)
        if expanded_query in _EMBED_CACHE:
            query_vector = _EMBED_CACHE[expanded_query]
        else:
            query_vector = await get_embedding(expanded_query)
            _cache_set(_EMBED_CACHE, expanded_query, query_vector)
        
        if not query_vector: 
            return None

        # 3. [검색 A] 표준계약서 (Standard) - 비교 기준
        standard_filter = models.Filter(
            must=[
                models.FieldCondition(key="category", match=models.MatchValue(value=tag_key)),
                models.FieldCondition(key="doc_type", match=models.MatchValue(value="standard"))
            ]
        )
        standard_result = qdrant_client.search(
            collection_name=COLLECTION_NAME,
            query_vector=query_vector,
            query_filter=standard_filter,
            limit=1,
            score_threshold=0.25
        )

        # 4. [검색 B] 법령/판례 (Evidence) - 위법 근거
        evidence_filter = models.Filter(
            must=[
                models.FieldCondition(key="category", match=models.MatchValue(value=tag_key)),
                models.FieldCondition(key="doc_type", match=models.MatchAny(any=["law", "precedent"]))
            ]
        )
        evidence_result = qdrant_client.search(
            collection_name=COLLECTION_NAME,
            query_vector=query_vector,
            query_filter=evidence_filter,
            limit=2,
            score_threshold=0.15
        )

        # 결과 구성
        final_result = {
            "standard": standard_result[0].payload if standard_result else None,
            "evidence": [res.payload for res in evidence_result]
        }

        # 결과가 아무것도 없으면 None 처리
        if not final_result["standard"] and not final_result["evidence"]:
            final_result = None

        _cache_set(_RAG_CACHE, cache_key, final_result)
        return final_result

    except Exception as e:
        print(f"❌ [Search Error] {e}")
        return None

# --------------------------------------------
# 메인 분석 함수 (구조 유지 + 로직 주입)
# --------------------------------------------
async def analyze_contract_with_rag(input_chunks, api_key):
    print("🚀 [RAG Step] 2단계: 검색 및 최종 분석 시작")
    analyzed_results = []
    seen_keys = set()

    if not api_key:
        return {"error": "API Key Missing"}

    # 1. 검색 단계 (Async Loop)
    try:
        valid_keys = set(TOXIC_TAGS.keys())
        candidates = []
        
        # 태그 매칭
        for idx, chunk in enumerate(input_chunks):
            raw_cats = chunk.get("categories", [])
            if isinstance(raw_cats, list): cats_set = set(raw_cats)
            elif isinstance(raw_cats, str): cats_set = set([c.strip() for c in raw_cats.split(",") if c.strip()])
            else: cats_set = set()

            valid_intersection = cats_set.intersection(valid_keys)
            if valid_intersection:
                target_tag = list(valid_intersection)[0]
                candidates.append((idx, chunk, target_tag))

        # 병렬 검색 수행 함수
        async def do_rag(idx, chunk, target_tag, semaphore):
            async with semaphore:
                print(f"   🔎 검색 중... [{idx}번] {target_tag}")
                # [변경] search_hybrid 호출
                rag_data = await search_hybrid(chunk["content"], target_tag)
                return idx, chunk, target_tag, rag_data

        max_parallel = int(os.getenv("RAG_PARALLEL", "6"))
        semaphore = asyncio.Semaphore(max(1, max_parallel))
        tasks = [asyncio.create_task(do_rag(idx, ch, tag, semaphore)) for idx, ch, tag in candidates]
        
        results = await asyncio.gather(*tasks, return_exceptions=True)

        # 결과 처리
        for item in results:
            if isinstance(item, Exception):
                continue
            
            idx, chunk, target_tag, rag_data = item
            
            # 검색 결과가 없으면 스킵 (둘 다 없으면 None 반환됨)
            if not rag_data:
                continue

            tag_info = TOXIC_TAGS[target_tag]
            
            # [변경] 1번 코드의 텍스트 가공 로직 적용
            # 1. 표준계약서 처리
            std_payload = rag_data.get("standard")
            if std_payload:
                standard_text = f"[표준계약서] {std_payload.get('text', '')}"
            else:
                standard_text = "⚠️ [정보 없음] 표준계약서에는 해당 내용에 대한 규정이 존재하지 않습니다."

            # 2. 법령/판례 처리
            evidence_texts = []
            ev_payloads = rag_data.get("evidence", [])
            if ev_payloads:
                for ev in ev_payloads:
                    dtype = "법령" if ev.get("doc_type") == "law" else "판례"
                    ref = ev.get("reference", "출처")
                    evidence_texts.append(f"🚨 [관련 {dtype}: {ref}] {ev.get('text')}")
                evidence_block = "\n".join(evidence_texts)
            else:
                evidence_block = "직접적으로 매칭되는 위법 사례는 검색되지 않음 (법리적 해석 필요)"

            
            print(f"\n🔎 [RAG Debug Info] ------------------------------------------------")
            print(f"🆔 CID: {chunk.get('cid', idx)}")
            print(f"🏷️ Tag: {target_tag}")
            print(f"📄 [사용자 조항]: {chunk['content'][:80]}...") # 너무 기니까 앞부분만
            print(f"📘 [표준계약서]: {standard_text[:80]}...")
            print(f"⚖️ [법령/판례]: {evidence_block[:100]}...") 
            print(f"--------------------------------------------------------------------\n")
            # 중복 제거 키
            key = (chunk.get("cid", f"chk-{idx}"), target_tag)
            if key in seen_keys:
                continue
            seen_keys.add(key)

            analyzed_results.append({
                "cid": chunk.get("cid", f"chk-{idx}"),
                "article": chunk.get("article"),
                "tag": target_tag,
                "tagName": tag_info["name"],
                "user_clause": chunk["content"],
                "standard_clause": standard_text,
                "legal_evidence": evidence_block, # [추가] 법적 근거 필드
                "legal_basis": tag_info["description"]
            })

    except Exception as e:
        print(f"❌ [Loop Error] 검색 중 에러: {e}")

    if not analyzed_results:
        print("⚠️ 발견된 독소조항 후보가 없습니다.")
        return {"results": [], "finalChecklist": []}

    if _MAX_RESULTS > 0:
        analyzed_results = analyzed_results[:_MAX_RESULTS]
        
    print(f"✅ [RAG Step] 총 {len(analyzed_results)}개 항목을 분석 요청합니다.")

    # 2. LLM 전송 데이터 최소화
    minimized_data = []
    for item in analyzed_results:
        minimized_data.append({
            "cid": item["cid"],
            "article": item.get("article"),
            "tag": item["tag"],
            "tagName": item["tagName"],
            "clause": item["user_clause"],
            "standard": item["standard_clause"],
            "evidence": item["legal_evidence"] # [변경] Evidence 필드 추가
        })
    
    system_prompt = """
    당신은 공정거래위원회 출신의 가맹사업법 전문 변호사 AI입니다.
    사용자의 [입력 조항]을 분석하여 '진짜 독소조항'만 찾아내야 합니다.

    [절대적인 판별 기준]
    1. **표준계약서 우선:** [표준계약서] 항목이 제공되고 그 내용과 [입력 조항]이 의미상 유사하다면(유사도 80% 이상), 절대 독소조항이 아닙니다. 이 경우 결과에 포함시키지 마십시오.
    2. **정당한 품질 통제 인정 (가장 중요):** 가맹본부가 브랜드 통일성을 위해 요구하는 아래 사항들은 '구속조건부 거래'가 아닙니다. 독소조항으로 분류하지 마십시오.
        - **인테리어/설비:** 감리비 수령 조건으로 점주의 직접 시공을 허용하거나, 본사 지정 업체를 '선택'할 수 있게 하는 경우 (강요 아님).
        - **영업시간/휴업:** 정당한 사유 없는 무단 휴업을 막기 위한 사전 승인/통지 절차.
        - **물품 공급:** 브랜드 맛과 품질 유지를 위한 필수 품목 지정.
    3. **증거의 관련성 확인:** [관련 법령/판례]가 제공되었더라도, [입력 조항]의 구체적인 상황과 맞지 않으면 무시하십시오. (예: 단순히 '인테리어' 단어가 같다고 해서 강요 판례를 적용하면 안 됨)

    [출력]
    위 기준에 비추어 **명백하게 점주에게 부당한 불이익을 주는 조항**만 JSON으로 출력하십시오.
    정상적인 경영 통제 조항은 과감히 제외하십시오.
    """

    # [변경] 1번 코드의 JSON Schema 적용
    contract_schema = {
        "type": "json_schema",
        "json_schema": {
            "name": "contract_analysis_response",
            "strict": True, 
            "schema": {
                "type": "object",
                "properties": {
                    "results": {
                        "type": "array",
                        "items": {
                            "type": "object",
                            "properties": {
                                "cid": {"type": "string"},
                                "tag": {"type": "string"},
                                "tagName": {"type": "string"},
                                "aiAnalysis": {"type": "string", "description": "위반 소지 및 표준계약서 대비 불리한 점 60자이내로 요약"},
                                "negotiationScript": {"type": "string","description": "60자이내로 요약"},
                                "checkItem": {"type": "string","description": "60자이내로 요약"}
                            },
                            "required": ["cid", "tag", "tagName", "aiAnalysis", "negotiationScript", "checkItem"],
                            "additionalProperties": False
                        }
                    },
                    "finalChecklist": {
                        "type": "array",
                        "items": {
                            "type": "object",
                            "properties": {
                                "title": {"type": "string"},
                                "content": {"type": "string"}
                            },
                            "required": ["title", "content"],
                            "additionalProperties": False
                        }
                    }
                },
                "required": ["results", "finalChecklist"],
                "additionalProperties": False
            }
        }
    }

    # --------------------------------------------
    # 배치 처리 및 병렬 호출 (기존 유지)
    # --------------------------------------------
    def _chunks(items, size):
        for i in range(0, len(items), size):
            yield items[i:i + size]

    def _merge_checklists(lists):
        merged = []
        seen = set()
        for lst in lists:
            for item in lst:
                key = (item.get("title", "").strip(), item.get("content", "").strip())
                if key in seen:
                    continue
                seen.add(key)
                merged.append(item)
        return merged[:3]

    async def _final_llm_call(async_client, chunk_data, label):
        user_data_str = json.dumps(chunk_data, ensure_ascii=False)
        print(f"⏳ [Final Step] LLM 호출 중... {label} (Model: gpt-5-mini)")
        
        response = await async_client.chat.completions.create(
            model="gpt-5.2",
            messages=[
                {"role": "system", "content": system_prompt},
                {"role": "user", "content": f"다음 계약 조항 데이터를 정밀 분석하여 진짜 독소조항만 추출하시오:\n{user_data_str}"}
            ],
            response_format=contract_schema,
            temperature=0.1, # [변경] 1번 코드 설정 반영 (창의성 억제)
            timeout=60
        )
        content = response.choices[0].message.content
        try:
            return json.loads(content)
        except json.JSONDecodeError:
            raise ValueError("LLM response is not valid JSON")

    try:
        batch_size = 5
        results_all = []
        checklists_all = []
        
        async_client = AsyncOpenAI(
            api_key=api_key,
            base_url="https://gms.ssafy.io/gmsapi/api.openai.com/v1/"
        )
        max_parallel = int(os.getenv("FINAL_PARALLEL", "6"))
        semaphore = asyncio.Semaphore(max(1, max_parallel))

        async def process_batch(idx, batch):
            async with semaphore:
                return await _final_llm_call(async_client, batch, f"[batch {idx}]")

        tasks = []
        for idx, batch in enumerate(_chunks(minimized_data, batch_size), start=1):
            tasks.append(asyncio.create_task(process_batch(idx, batch)))

        outputs = await asyncio.gather(*tasks, return_exceptions=True)
        await async_client.close()

        for output in outputs:
            if isinstance(output, Exception):
                print(f"⚠️ [Batch Error] {output}")
                continue
            if isinstance(output, dict):
                if isinstance(output.get("results"), list):
                    results_all.extend(output["results"])
                if isinstance(output.get("finalChecklist"), list):
                    checklists_all.append(output["finalChecklist"])

        merged = {
            "results": results_all,
            "finalChecklist": _merge_checklists(checklists_all)
        }
        print("🎉 [Final Step] 전체 분석 완료")
        return merged

    except Exception as e:
        print(f"❌ [Final Step Error] LLM 호출 실패: {e}")
        # Fallback 처리
        fallback_results = []
        for res in analyzed_results:
            fallback_results.append({
                "cid": res["cid"],
                "tag": res["tag"],
                "tagName": res["tagName"],
                "aiAnalysis": "서버 오류로 분석을 완료하지 못했습니다.",
                "negotiationScript": "재시도 요망",
                "checkItem": "확인 필요"
            })
            
        return {
            "results": fallback_results,
            "finalChecklist": [{"title": "오류", "content": "AI 분석 중단"}]
        }