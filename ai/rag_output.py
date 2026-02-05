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
    print(" [Import Error] database.py 또는 toxic.py 누락")
    TOXIC_TAGS = {}

_RAG_CACHE = {}
_EMBED_CACHE = {}
_CACHE_MAX = int(os.getenv("RAG_CACHE_MAX", "1000"))
_MIN_SCORE = float(os.getenv("RAG_MIN_SCORE", "0.0"))
_MAX_RESULTS = int(os.getenv("MAX_TOXIC_RESULTS", "0"))

def _cache_set(cache, key, value):
    if len(cache) >= _CACHE_MAX:
        cache.clear()
    cache[key] = value

async def search_with_tag_filter(user_text, tag_key):
    try:
        cache_key = (tag_key, user_text)
        if cache_key in _RAG_CACHE:
            return _RAG_CACHE[cache_key]

        if user_text in _EMBED_CACHE:
            query_vector = _EMBED_CACHE[user_text]
        else:
            query_vector = await get_embedding(user_text)
            _cache_set(_EMBED_CACHE, user_text, query_vector)
        if not query_vector: return None

        rag_filter = models.Filter(
            must=[models.FieldCondition(key="category", match=models.MatchValue(value=tag_key))]
        )
        search_result = qdrant_client.search(
            collection_name=COLLECTION_NAME,
            query_vector=query_vector,
            query_filter=rag_filter,
            limit=3,
            score_threshold=0.05
        )
        if search_result:
            result = {"payload": search_result[0].payload, "score": search_result[0].score}
        else:
            result = None
        _cache_set(_RAG_CACHE, cache_key, result)
        return result
    except Exception:
        return None

async def analyze_contract_with_rag(input_chunks, api_key):
    print(" [RAG Step] 2단계: 검색 및 최종 분석 시작")
    analyzed_results = []
    seen_keys = set()

    if not api_key:
        return {"error": "API Key Missing"}
        
    client = OpenAI(
        api_key=api_key,
        base_url="https://gms.ssafy.io/gmsapi/api.openai.com/v1/"
    )

    try:
        valid_keys = set(TOXIC_TAGS.keys())
        candidates = []
        for idx, chunk in enumerate(input_chunks):
            raw_cats = chunk.get("categories", [])
            if isinstance(raw_cats, list): cats_set = set(raw_cats)
            elif isinstance(raw_cats, str): cats_set = set([c.strip() for c in raw_cats.split(",") if c.strip()])
            else: cats_set = set()

            valid_intersection = cats_set.intersection(valid_keys)
            if valid_intersection:
                target_tag = list(valid_intersection)[0]
                candidates.append((idx, chunk, target_tag))

        async def do_rag(idx, chunk, target_tag, semaphore):
            async with semaphore:
                print(f"   🔎 검색 중... [{idx}번] {target_tag}")
                rag_data = await search_with_tag_filter(chunk["content"], target_tag)
                return idx, chunk, target_tag, rag_data

        max_parallel = int(os.getenv("RAG_PARALLEL", "6"))
        semaphore = asyncio.Semaphore(max(1, max_parallel))
        tasks = [asyncio.create_task(do_rag(idx, ch, tag, semaphore)) for idx, ch, tag in candidates]
        results = await asyncio.gather(*tasks, return_exceptions=True)

        for item in results:
            if isinstance(item, Exception):
                continue
            idx, chunk, target_tag, rag_data = item
            tag_info = TOXIC_TAGS[target_tag]
            score = None
            payload = None
            if rag_data:
                payload = rag_data.get("payload")
                score = rag_data.get("score")
            if score is not None and score < _MIN_SCORE:
                continue
            standard_text = payload.get("text", "") if payload else "관련 비교 데이터 없음"
            ref_info = f"(출처: {payload.get('reference', 'DB')})" if payload else ""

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
                "standard_clause": f"{standard_text} {ref_info}",
                "legal_basis": tag_info["description"],
                "_score": score
            })

    except Exception as e:
        print(f" [Loop Error] 검색 중 에러: {e}")

    if not analyzed_results:
        print(" 발견된 독소조항이 없습니다.")
        return {"results": [], "finalChecklist": []}

    if analyzed_results:
        analyzed_results.sort(key=lambda x: (x.get("_score") is not None, x.get("_score", 0)), reverse=True)
        if _MAX_RESULTS > 0:
            analyzed_results = analyzed_results[:_MAX_RESULTS]
    print(f" [RAG Step] 총 {len(analyzed_results)}개 항목을 분석 요청합니다.")

    minimized_data = []
    for item in analyzed_results:
        minimized_data.append({
            "cid": item["cid"],
            "article": item.get("article"),
            "tag": item["tag"],
            "tagName": item["tagName"],
            "clause": item["user_clause"][:100],
            "standard": item["standard_clause"][:100]
        })

    system_prompt = """
    당신은 가맹사업법 전문 변호사 AI입니다.
    사용자가 제공한 계약 조항 리스트를 분석하여, 문제가 있는 조항에 대해서만 각 조항의 문제점과 협상 가이드를 작성하세요.
    문제가 있는 조항에 대해서만 제공된 JSON 스키마에 맞춰 정확한 데이터를 생성해야 합니다.
    """

    # [변경 2] 원하는 출력 포맷을 JSON Schema로 정의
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
                                "cid": {"type": "string", "description": "입력받은 cid 그대로 반환"},
                                "tag": {"type": "string", "description": "입력받은 tag 그대로 반환"},
                                "tagName": {"type": "string", "description": "입력받은 tagName 그대로 반환"},
                                "aiAnalysis": {"type": "string", "description": "법적 위반 소지 및 판례 기반 독소조항인 이유 요약. (핵심 위주 3문장 이내)"},
                                "negotiationScript": {"type": "string", "description": "가맹점주가 본사에 수정 요청할 때 사용할 정중한 멘트"},
                                "checkItem": {"type": "string", "description": "협상 시 확인해야 할 체크 포인트 (단답형)"}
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
                                "title": {"type": "string", "description": "핵심 체크리스트 제목"},
                                "content": {"type": "string", "description": "구체적인 행동 지침"}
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
            model="gpt-5-mini",
            messages=[
                {"role": "system", "content": system_prompt},
                {"role": "user", "content": f"다음 계약 조항 데이터를 분석하고 독소조항만 알려줘:\n{user_data_str}"}
            ],
            response_format=contract_schema,
            temperature=1,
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
        print("🎉 [Final Step] 분할 호출 성공")
        return merged

    except Exception as e:
        print(f" [Final Step Error] LLM 호출 실패: {e}")
        fallback_results = []
        for res in analyzed_results:
            fallback_results.append({
                "cid": res["cid"],
                "article": res.get("article"),
                "tag": res["tag"],
                "tagName": res["tagName"],
                "aiAnalysis": "서버 연결 지연으로 상세 분석을 불러오지 못했습니다.",
                "reason": "분석 실패로 근거를 제공하지 못했습니다.",
                "negotiationScript": "서버 연결 후 다시 시도해주세요.",
                "checkItem": "재확인 필요"
            })
            
        return {
            "results": fallback_results,
            "finalChecklist": [{"title": "시스템 오류", "content": "AI 분석을 완료하지 못했습니다."}]
        }