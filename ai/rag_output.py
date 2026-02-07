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

DATA_DIR = "./data" # json 파일들이 있는 경로

# --------------------------------------------
# 1. 파일 데이터 로드 (In-Memory DB)
# --------------------------------------------
LAW_DB = {}
PRECEDENT_DB = {}

def load_reference_data():
    global LAW_DB, PRECEDENT_DB
    
    print(f"📂 [System] 참조 데이터 로딩 시작 (경로: {os.path.abspath(DATA_DIR)})")
    
    # 1. 법률 로드
    law_path = os.path.join(DATA_DIR, "laws.json")
    if os.path.exists(law_path):
        try:
            with open(law_path, "r", encoding="utf-8") as f:
                laws = json.load(f)
                LAW_DB = {str(item["id"]): item for item in laws}
                print(f"   ✅ 법률(laws.json) 로드 완료: {len(LAW_DB)}개")
        except Exception as e:
            print(f"   ❌ laws.json 로드 에러: {e}")
    else:
        print(f"   ❌ laws.json 파일이 없습니다!")

    # 2. 판례 로드
    prec_path = os.path.join(DATA_DIR, "precedents.json")
    if os.path.exists(prec_path):
        try:
            with open(prec_path, "r", encoding="utf-8") as f:
                precedents = json.load(f)
                PRECEDENT_DB = {str(item["id"]): item for item in precedents}
                print(f"   ✅ 판례(precedents.json) 로드 완료: {len(PRECEDENT_DB)}개")
        except Exception as e:
            print(f"   ❌ precedents.json 로드 에러: {e}")
    else:
        print(f"   ❌ precedents.json 파일이 없습니다!")

if not LAW_DB:
    load_reference_data()


# --------------------------------------------
# 전역 설정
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
# [Helper] 파일 조회 함수
# --------------------------------------------
def fetch_law_and_precedents_from_file(law_id):
    if not law_id:
        return None
    
    target_id = str(law_id).strip()

    if target_id not in LAW_DB:
        return None

    # 1. 법률 원문
    law_obj = LAW_DB[target_id]
    result = {
        "text": law_obj.get("text", "본문 없음"),
        "precedents": []
    }

    # 2. 판례 조회
    raw_prec = law_obj.get("precedent")
    
    prec_ids = []
    if raw_prec is None or raw_prec == "null":
        prec_ids = []
    elif isinstance(raw_prec, list):
        prec_ids = raw_prec
    elif isinstance(raw_prec, str):
        prec_ids = [raw_prec]

    for pid in prec_ids:
        if pid in PRECEDENT_DB:
            p_obj = PRECEDENT_DB[pid]
            result["precedents"].append({
                "id": pid,
                "text": p_obj.get("text", ""),
                "refer": p_obj.get("metadata", {}).get("refer", "출처 미상")
            })
            
    return result

# --------------------------------------------
# [핵심] 하이브리드 검색
# --------------------------------------------
async def search_hybrid(user_text, tag_key):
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

        # 1. 표준계약서 검색 (표준계약서는 카테고리가 정확하다고 가정하고 필터 유지)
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

        # 2. 독소조항 예시 검색 (🔥 수정됨: 카테고리 필터 제거)
        # 데이터에 category가 누락되었으므로 필터를 걸면 검색되지 않음.
        # 따라서 벡터 유사도(query_vector)에만 의존하여 검색하도록 수정.
        evidence_filter = models.Filter(
            must=[
                # models.FieldCondition(key="category", match=models.MatchValue(value=tag_key)), # 제거됨
                models.FieldCondition(key="doc_type", match=models.MatchValue(value="toxic_example"))
            ]
        )
        
        toxic_results = qdrant_client.search(
            collection_name=COLLECTION_NAME,
            query_vector=query_vector,
            query_filter=evidence_filter,
            limit=3, 
            score_threshold=0.25
        )

        # 3. [FILE JOIN] 독소조항 -> 법률 -> 판례
        deep_evidence_list = []
        
        for hit in toxic_results:
            payload = hit.payload
            law_id = payload.get("law_id") 
            
            law_info = fetch_law_and_precedents_from_file(law_id)
            
            evidence_item = {
                "toxic_example": payload.get("text"),
                "law_text": law_info["text"] if law_info else "관련 법률 정보 없음 (ID 매칭 실패)",
                "precedents": law_info["precedents"] if law_info else []
            }
            deep_evidence_list.append(evidence_item)

        final_result = {
            "standard": standard_result[0].payload if standard_result else None,
            "evidence": deep_evidence_list
        }

        if not final_result["standard"] and not final_result["evidence"]:
            return None

        _cache_set(_RAG_CACHE, cache_key, final_result)
        return final_result

    except Exception as e:
        print(f"❌ [Search Error] {e}")
        return None

# --------------------------------------------
# 포맷팅 함수
# --------------------------------------------
def format_evidence_block(evidence_list):
    if not evidence_list:
        return "직접적으로 매칭되는 위법 사례나 법령 정보가 검색되지 않았습니다."
    
    formatted_text = ""
    for idx, item in enumerate(evidence_list, 1):
        formatted_text += f"\n<참고 근거 {idx}>\n"
        formatted_text += f"1. 유사 위반 사례: \"{item['toxic_example']}\"\n"
        formatted_text += f"2. 관련 법령: {item['law_text']}\n"
        
        if item['precedents']:
            formatted_text += "3. 관련 판례:\n"
            for p_idx, case in enumerate(item['precedents'], 1):
                formatted_text += f"   ({p_idx}) [판결: {case['refer']}] {case['text']}\n"
        else:
            formatted_text += "3. 관련 판례: 데이터 없음\n"
        
        formatted_text += "-" * 30 + "\n"
        
    return formatted_text

# --------------------------------------------
# Main Analysis
# --------------------------------------------
async def analyze_contract_with_rag(input_chunks, api_key):
    print("🚀 [RAG Step] 2단계: 검색 및 최종 분석 시작")
    analyzed_results = []
    seen_keys = set()

    if not api_key:
        return {"error": "API Key Missing"}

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
                print(f"   🔎 검색 중... [{idx}번] Tag: {target_tag}")
                rag_data = await search_hybrid(chunk["content"], target_tag)
                return idx, chunk, target_tag, rag_data

        max_parallel = int(os.getenv("RAG_PARALLEL", "6"))
        semaphore = asyncio.Semaphore(max(1, max_parallel))
        tasks = [asyncio.create_task(do_rag(idx, ch, tag, semaphore)) for idx, ch, tag in candidates]
        
        results = await asyncio.gather(*tasks, return_exceptions=True)

        for item in results:
            if isinstance(item, Exception):
                continue
            
            idx, chunk, target_tag, rag_data = item
            if not rag_data: 
                continue

            tag_info = TOXIC_TAGS[target_tag]
            
            std_payload = rag_data.get("standard")
            standard_text = f"[표준계약서] {std_payload.get('text', '')}" if std_payload else "⚠️ [정보 없음] 표준계약서 규정 부재"

            evidence_block = format_evidence_block(rag_data.get("evidence", []))

            # ----------------------------------------------------
            # 📢 [출력] 사용자가 원한 상세 데이터 보기
            # ----------------------------------------------------
            print(f"\n========================================================")
            print(f"🆔 조항 ID: {chunk.get('cid', idx)}")
            print(f"🏷️ 분류 태그: {target_tag} ({tag_info['name']})")
            print(f"📄 사용자의 계약 조항:\n   \"{chunk['content'][:100]}...\"") # 너무 길면 자름
            print(f"\n⚖️ [표준계약서 비교]")
            print(f"   {standard_text}")
            print(f"---------------- [ 검색된 법적 근거 (Evidence) ] ----------------")
            print(evidence_block) # 💡 여기서 전체 내용을 출력합니다!
            print(f"========================================================\n")
            # ----------------------------------------------------

            key = (chunk.get("cid", f"chk-{idx}"), target_tag)
            if key in seen_keys: continue
            seen_keys.add(key)

            analyzed_results.append({
                "cid": chunk.get("cid", f"chk-{idx}"),
                "article": chunk.get("article"),
                "tag": target_tag,
                "tagName": tag_info["name"],
                "user_clause": chunk["content"],
                "standard_clause": standard_text,
                "legal_evidence": evidence_block,
                "legal_basis": tag_info["description"]
            })

    except Exception as e:
        print(f"❌ [Loop Error] 전체 루프 에러: {e}")
        
    analyzed_results.sort(key=lambda x: str(x["cid"])) #비동기 결과 정렬하기
    if not analyzed_results:
        print("⚠️ [Result] 발견된 독소조항 후보가 없습니다.")
        return {"results": [], "finalChecklist": []}

    if _MAX_RESULTS > 0:
        analyzed_results = analyzed_results[:_MAX_RESULTS]
        
    print(f"✅ [Result] 총 {len(analyzed_results)}개 항목 LLM 분석 시작.")

    minimized_data = []
    for item in analyzed_results:
        minimized_data.append({
            "cid": item["cid"],
            "article": item.get("article"),
            "tag": item["tag"],
            "tagName": item["tagName"],
            "clause": item["user_clause"],
            "standard": item["standard_clause"],
            "evidence": item["legal_evidence"]
        })
    
    system_prompt = """
    당신은 공정거래위원회 출신의 가맹사업법 전문 변호사 AI입니다.
    사용자의 [입력 조항]이 제공된 [참고 근거(법령 및 판례)]에 비추어 독소조항인지 판단하십시오.

    [판단 기준]
    1. **표준계약서 우선:** 표준계약서와 문맥이 100% 유사하면 정상 조항입니다.
    2. **법적 근거 기반:** 'evidence'에 제공된 법령과 판례를 근거로 판단하십시오.
       - 법령 위반이나 판례와 유사한 상황이면 '독소조항'으로 판단합니다.
       - 제공된 evidence가 계약서 조항과 관련 없을 수 있습니다. 변호사로서 현명한 판단 내려주세요. 
       - 판례가 없는 경우(Null), 법령 텍스트와 상식에 기반해 판단하십시오.
       - 법령 조차 없는 경우 독소조항인지 아주 꼼꼼하게 검증하십시오. 일반적인 조항이라면 독소조항이 아닙니다.
    3. **정당한 사유:** 품질 유지, 브랜드 통일성을 위한 합리적 요구는 독소조항이 아닙니다.
    
    [정상 조항 예시 - 이런 조항은 정상 조항입니다. 의미를 잘 판단하십시오.]
    조항: ④ 방문점검은 영업시간 중에 이루어져야 하며 이는 양 당사자의 합의에 따라 변경될 수 있다.
    판단: 양 당사자간의 합의로 방문점검 시간을 조정할 수 있으므로 정상 조항임.
    
    조항: ① 가맹점사업자는 주 5일 이상 월 20일 이상 개장하여야 하고, 연속하여 7 일 이상 임의로 휴업할 수 없다.
    판단: "임의로 휴업할 수 없다"는 것은 합의를 통해서는 휴업할 수 있다는 뜻이므로 정상 조항임.
    
    조항: ③ 가맹본부는 가맹점사업자가 영업 지역 내의 다른 점포로의 이전 승인 을 요청하는 경우 이전희망 점포가 승인 당시의 승인요건을 충족하면 이를 조건 없이 승인한다. 다만 가맹본부는 현저한 매출저하가 예상되 는 경우 관련 서류를 첨부하여 의견을 제시할 수 있으며, 그로 인한 최종적인 결정 및 책임은 가맹점사업자가 부담한다.
    판단: 가맹점사업자가 이전을 요청하고 가맹 본부는 이에 대해 의견 제시만 한다는 뜻이므로 정상조항임.

    [출력]
    진짜 독소조항만 JSON으로 출력하십시오.
    """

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
                                "aiAnalysis": {"type": "string", "description": "제공된 법령 및 판례 정보를 인용하여 100자 이내로 위반 소지를 설명하되, 초등학생도 알아들을 수 있게 설명. (예: '제6조에 의거...', '관련 판례에 따르면...') 판례가 만약 이 조항과 딱맞는 상황이라면 판례를 먼저 근거로 제시할 것"},
                                "negotiationScript": {"type": "string","description": "100자 이내로 초등학생도 알아들을 수 있게 설명"},
                                "checkItem": {"type": "string","description": "60자 이내로 초등학생도 알아들을 수 있게 설명"}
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

    def _chunks(items, size):
        for i in range(0, len(items), size):
            yield items[i:i + size]

    def _merge_checklists(lists):
        merged = []
        seen = set()
        for lst in lists:
            for item in lst:
                key = (item.get("title", "").strip(), item.get("content", "").strip())
                if key in seen: continue
                seen.add(key)
                merged.append(item)
        return merged[:3]

    async def _final_llm_call(async_client, chunk_data, label):
        user_data_str = json.dumps(chunk_data, ensure_ascii=False)
        print(f"⏳ [LLM] 호출 중... {label}")
        
        response = await async_client.chat.completions.create(
            model="gpt-5.2", 
            messages=[
                {"role": "system", "content": system_prompt},
                {"role": "user", "content": f"다음 계약 조항 데이터를 정밀 분석하여 진짜 독소조항만 추출하시오:\n{user_data_str}"}
            ],
            response_format=contract_schema,
            temperature=0
        )
        content = response.choices[0].message.content
        return json.loads(content)

    try:
        batch_size = 5
        results_all = []
        checklists_all = []
        
        async_client = AsyncOpenAI(
            api_key=api_key,
            base_url="https://gms.ssafy.io/gmsapi/api.openai.com/v1/"
        )
        
        tasks = []
        for idx, batch in enumerate(_chunks(minimized_data, batch_size), start=1):
            tasks.append(_final_llm_call(async_client, batch, f"[batch {idx}]"))

        outputs = await asyncio.gather(*tasks, return_exceptions=True)
        await async_client.close()

        for output in outputs:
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
        return {"results": [], "finalChecklist": []}