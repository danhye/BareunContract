# # ai/category_tagging.py

# import re
# import json
# import time
# from openai import OpenAI

# # ==========================================
# # 1. 파서 (키 이름 변경: cid -> CID, content -> paragraph)
# # ==========================================
# def parse_contract_text(raw_text):
#     parsed_data = []
#     # 정규식: CID | 제목 >>> 내용 <<<END-CID>>>
#     pattern = re.compile(r"<<<CID:(.*?) \| (.*?)>>>(.*?)<<<END-CID>>>", re.DOTALL)
#     matches = pattern.findall(raw_text)
    
#     for cid, title, content in matches:
#         # 태그 및 공백 정리
#         clean_content = re.sub(r"\"", "", content)
#         clean_content = re.sub(r"\[PAGE.*?\]", "", clean_content)
#         clean_content = re.sub(r"\[TABLE.*?\]", "", clean_content)
#         clean_content = re.sub(r"\"", "", clean_content) 
#         clean_content = clean_content.strip()

#         parsed_data.append({
#             "cid": cid.strip(),          # 요청하신 대로 대문자 CID
#             "article": title.strip(),    # article 유지
#             "content": clean_content,  # content -> paragraph로 변경
#             "categories": [],  # content -> paragraph로 변경
#             # category는 나중에 채움
#         })
#     return parsed_data

# # ==========================================
# # 2. AI 분석 요청 (로직 동일)
# # ==========================================
# def get_categories_from_gpt(contents_list, client):
#     batch_size = len(contents_list)
#     if batch_size == 0: return []

#     MODEL_NAME = "gpt-4o"

#     system_prompt = f"""
#     당신은 계약서 독소조항 판별기입니다.
#     [임무]
#     1. 입력된 {batch_size}개의 조항 내용을 순서대로 분석하세요.
#     2. 출력은 반드시 **JSON 포맷**이어야 합니다.
#     3. 'categories_batch' 키 안에 리스트의 리스트 형태로 결과를 담으세요.
    
#     [카테고리 목록]:
#     penalty, interior, essential, territory, hours, ad_promo, termination, non_compete, transfer, false_info, normal

#     [출력 예시 (JSON)]:
#     {{ "categories_batch": [ ["interior"], ["penalty", "termination"] ] }}
#     """

#     user_prompt = f"아래 {batch_size}개 조항 분석해서 JSON 반환해.\n[목록]: {json.dumps(contents_list, ensure_ascii=False)}"

#     try:
#         response = client.chat.completions.create(
#             model=MODEL_NAME,
#             messages=[
#                 {"role": "system", "content": system_prompt},
#                 {"role": "user", "content": user_prompt}
#             ],
#             response_format={"type": "json_object"},
#             temperature=0
#         )
#         parsed = json.loads(response.choices[0].message.content)
#         if "categories_batch" in parsed: return parsed["categories_batch"]
#         if isinstance(parsed, list): return parsed
#         return [["normal"]] * batch_size 
#     except Exception as e:
#         print(f"❌ API 에러: {e}")
#         return [["normal"]] * batch_size

# # ==========================================
# # ★ 3. 통합 실행 함수 (결과 포맷팅 수정)
# # ==========================================
# def process_contract_and_tag(raw_text, api_key):
#     if not api_key:
#         print("⚠️ 오류: API 키가 없습니다.")
#         return []

#     client = OpenAI(api_key=api_key, base_url="https://gms.ssafy.io/gmsapi/api.openai.com/v1/")

#     # 1. 파싱 (CID, article, paragraph 생성)
#     full_data = parse_contract_text(raw_text)
#     total_count = len(full_data)
    
#     if total_count == 0:
#         return []

#     # 2. 배치 처리 및 카테고리 매핑
#     BATCH_SIZE = 10
#     print(f"🚀 [Category Tagging] 분석 시작 (총 {total_count}개)...")

#     for i in range(0, total_count, BATCH_SIZE):
#         batch_items = full_data[i : i + BATCH_SIZE]
#         batch_contents = [item['content'] for item in batch_items] # content -> paragraph
        
#         categories_result = get_categories_from_gpt(batch_contents, client)

#         # 결과 합치기 (여기서 포맷을 정확히 맞춤)
#         if len(categories_result) == len(batch_items):
#             for idx, cats in enumerate(categories_result):
#                 # 🔴 중요: 리스트(["interior"])를 문자열("interior")로 변환
#                 # 만약 ["penalty", "termination"] 처럼 2개면 콤마로 이음
#                 batch_items[idx]['categories'] = cats if cats else ["normal"]
#         else:
#             for item in batch_items: 
#                 item['categories'] = ["normal"]
            
#         time.sleep(0.5) 
        
#     return full_data

# # from fastapi import FastAPI, HTTPException
# # from pydantic import BaseModel
# # import uvicorn
# # import re
# # import json
# # import time
# # from ai.database import GMS_KEY
# # from openai import OpenAI
# # import os
# # from dotenv import load_dotenv


# # GMS_API_KEY = os.getenv("GMS_API_KEY")
# # GMS_BASE_URL = "https://gms.ssafy.io/gmsapi/api.openai.com/v1/"

# # client = OpenAI(
# #     api_key=GMS_KEY,
# #     base_url=GMS_BASE_URL
# # )

# # MODEL_NAME = "gpt-4o"

# # # ==========================================
# # # 2. 데이터 모델 (요청 바디 정의)
# # # ==========================================
# # class ContractRequest(BaseModel):
# #     text: str  # 백엔드에서 보낼 계약서 전체 텍스트

# # # ==========================================
# # # 3. 파서 (기존 로직 유지)
# # # ==========================================
# # def parse_contract_text(raw_text):
# #     parsed_data = []
    
# #     # 정규식: CID | 제목 >>> 내용 <<<END-CID>>>
# #     pattern = re.compile(r"<<<CID:(.*?) \| (.*?)>>>(.*?)<<<END-CID>>>", re.DOTALL)
# #     matches = pattern.findall(raw_text)
    
# #     # 디버깅: 서버 로그에 출력됨
# #     print(f"🔍 [Parser] 정규식 매칭 성공 개수: {len(matches)}")

# #     for cid, title, content in matches:
# #         # 태그 및 공백 정리
# #         clean_content = re.sub(r"\"", "", content)
# #         clean_content = re.sub(r"\[PAGE.*?\]", "", clean_content)
# #         clean_content = re.sub(r"\[TABLE.*?\]", "", clean_content)
# #         clean_content = re.sub(r"\"", "", clean_content) 
# #         clean_content = clean_content.strip()

# #         parsed_data.append({
# #             "cid": cid.strip(),
# #             "article": title.strip(),
# #             "content": clean_content,
# #             "categories": [] 
# #         })
# #     return parsed_data

# # # ==========================================
# # # 4. AI 분석 요청 (기존 프롬프트 유지)
# # # ==========================================
# # def get_categories_from_gpt(contents_list):
# #     batch_size = len(contents_list)
# #     if batch_size == 0: return []

# #     system_prompt = f"""
# #     당신은 계약서 독소조항 판별기입니다.

# #     [임무]
# #     1. 입력된 {batch_size}개의 조항 내용을 순서대로 분석하세요.
# #     2. 출력은 반드시 **JSON 포맷**이어야 합니다.
# #     3. 'categories_batch' 키 안에 리스트의 리스트 형태로 결과를 담으세요.

# #     [카테고리 목록]:
# #     1. penalty (위약금/손해배상: 과도한 해지 위약금, 이중 배상 등)
# #     2. interior (인테리어: 점포환경개선 강요, 리뉴얼 비용 전가)
# #     3. essential (필수품목: 시중에서 살 수 있는 물품을 강제로 본사에서 사게 함)
# #     4. territory (영업지역: 인근에 본사 직영점/가맹점 출점, 영업구역 축소)
# #     5. hours (영업시간: 심야 영업 강요, 영업 시간 단축 거부)
# #     6. ad_promo (광고판촉: 점주 동의 없는 광고비 집행 및 비용 전가)
# #     7. termination (부당해지: 해지 절차(2개월 유예, 2회 통지) 위반 및 갱신 거절 사유가 불명확함)
# #     8. non_compete (경업금지: 계약 종료 후 동종 업계 창업 과도하게 제한)
# #     9. transfer (양도제한: 양도양수 시 과도한 간섭이나 거절)
# #     10. false_info (허위과장 정보제공: 객관적 근거 없이 예상 매출액, 수익 등을 부풀리거나 중요 사실을 은폐하여 제공)
# #     11. normal (일반조항)

# #     [출력 예시 (JSON)]:
# #     {{
# #         "categories_batch": [
# #             ["interior"],
# #             ["penalty", "termination"],
# #             ["normal"]
# #         ]
# #     }}
# #     """

# #     user_prompt = f"""
# #     아래 {batch_size}개의 조항 내용을 분석해서 **JSON**으로 반환해.
# #     [조항 내용 목록]:
# #     {json.dumps(contents_list, ensure_ascii=False)}
# #     """

# #     try:
# #         response = client.chat.completions.create(
# #             model=MODEL_NAME,
# #             messages=[
# #                 {"role": "system", "content": system_prompt},
# #                 {"role": "user", "content": user_prompt}
# #             ],
# #             response_format={"type": "json_object"},
# #             temperature=0
# #         )

# #         result_text = response.choices[0].message.content
# #         parsed = json.loads(result_text)

# #         if "categories_batch" in parsed:
# #             return parsed["categories_batch"]
# #         if isinstance(parsed, list):
# #             return parsed
# #         return []

# #     except Exception as e:
# #         print(f"❌ API 에러: {e}")
# #         # 에러 발생 시 해당 배치만큼 'normal'로 채워서 반환 (서버 죽지 않게 방어)
# #         return [["normal"]] * batch_size

# # # ==========================================
# # # 5. API 엔드포인트 (백엔드 연결용)
# # # ==========================================
# # @app.post("/analyze-file")
# # async def analyze_contract(background_tasks: BackgroundTasks,
# #                                file: UploadFile = File(...),
# #                                contractId: str = Form(...)):
# #     print("📥 [API 요청] 분석 요청이 들어왔습니다!")
# #     content = await file.read()
# #     raw_text = content.decode("utf-8")
    
# #     # 1. 파싱 (메모리 상에서 처리)
# #     full_data = parse_contract_text(raw_text)
# #     total_count = len(full_data)
# #     print(f"   - 파싱 완료: 총 {total_count}개 조항")

# #     if total_count == 0:
# #         return {"status": "error", "message": "조항을 찾을 수 없습니다.", "result": []}

# #     # 2. 배치 처리 (GPT 호출)
# #     BATCH_SIZE = 10
# #     print(f"🚀 AI 분석 시작...")

# #     for i in range(0, total_count, BATCH_SIZE):
# #         batch_items = full_data[i : i + BATCH_SIZE]
# #         batch_contents = [item['content'] for item in batch_items]

# #         print(f"   👉 배치 처리 중 ({i+1}~{min(i+BATCH_SIZE, total_count)})...")

# #         # AI 호출
# #         categories_result = get_categories_from_gpt(batch_contents)

# #         # 결과 합치기
# #         if len(categories_result) == len(batch_items):
# #             for idx, cats in enumerate(categories_result):
# #                 batch_items[idx]['categories'] = cats
# #         else:
# #             print(f"⚠️ 경고: 개수 불일치! 안전하게 normal 처리합니다.")
# #             for item in batch_items:
# #                 item['categories'] = ["normal"]
        
# #         # 딜레이 (너무 빠르면 API 제한 걸릴 수 있음)
# #         time.sleep(0.5)

# #     print("✅ [분석 완료] 결과를 반환합니다.")
    
# #     # 3. 결과 반환 (JSON)
# #     return {
# #         "status": "success",
# #         "total_clauses": total_count,
# #         "result": full_data
# #     }
import re
import json
import asyncio  # time 대신 asyncio 사용
from openai import AsyncOpenAI # 비동기 클라이언트 사용

# ==========================================
# 1. 파서 (변경 없음)
# ==========================================
def parse_contract_text(raw_text):
    parsed_data = []
    # 정규식: CID | 제목 >>> 내용 <<<END-CID>>>
    pattern = re.compile(r"<<<CID:(.*?) \| (.*?)>>>(.*?)<<<END-CID>>>", re.DOTALL)
    matches = pattern.findall(raw_text)
    
    for cid, title, content in matches:
        clean_content = re.sub(r"\"", "", content)
        clean_content = re.sub(r"\[PAGE.*?\]", "", clean_content)
        clean_content = re.sub(r"\[TABLE.*?\]", "", clean_content)
        clean_content = re.sub(r"\"", "", clean_content) 
        clean_content = clean_content.strip()

        parsed_data.append({
            "cid": cid.strip(),          # 요청하신 대로 대문자 CID
            "article": title.strip(),    # article 유지
            "content": clean_content,  # content -> paragraph로 변경
            "categories": [],  # content -> paragraph로 변경
            # category는 나중에 채움
        })
    return parsed_data

# ==========================================
# 2. AI 분석 요청 (Async 적용)
# ==========================================
async def get_categories_from_gpt(contents_list, client):
    batch_size = len(contents_list)
    if batch_size == 0: return []

    MODEL_NAME = "gpt-4o"

    system_prompt = f"""
    당신은 계약서 독소조항 판별기입니다.
    [임무]
    1. 입력된 {batch_size}개의 조항 내용을 순서대로 분석하세요.
    2. 출력은 반드시 **JSON 포맷**이어야 합니다.
    3. 'categories_batch' 키 안에 리스트의 리스트 형태로 결과를 담으세요.
    
    [카테고리 목록]:
    penalty, interior, essential, territory, hours, ad_promo, termination, non_compete, transfer, false_info, normal

    [출력 예시 (JSON)]:
    {{ "categories_batch": [ ["interior"], ["penalty", "termination"] ] }}
    """

    user_prompt = f"아래 {batch_size}개 조항 분석해서 JSON 반환해.\n[목록]: {json.dumps(contents_list, ensure_ascii=False)}"

    try:
        # ★ 비동기 호출 (await 사용)
        response = await client.chat.completions.create(
            model=MODEL_NAME,
            messages=[
                {"role": "system", "content": system_prompt},
                {"role": "user", "content": user_prompt}
            ],
            response_format={"type": "json_object"},
            temperature=0
        )
        parsed = json.loads(response.choices[0].message.content)
        if "categories_batch" in parsed: return parsed["categories_batch"]
        if isinstance(parsed, list): return parsed
        return [["normal"]] * batch_size 
    except Exception as e:
        print(f"❌ API 에러: {e}")
        return [["normal"]] * batch_size

# ==========================================
# ★ 3. 통합 실행 함수 (Async 적용)
# ==========================================
async def process_contract_and_tag(raw_text, api_key):
    if not api_key:
        print("⚠️ 오류: API 키가 없습니다.")
        return []

    # ★ AsyncOpenAI 사용
    client = AsyncOpenAI(api_key=api_key, base_url="https://gms.ssafy.io/gmsapi/api.openai.com/v1/")

    # 1. 파싱 (동기 함수지만 여기서 호출해도 무방)
    full_data = parse_contract_text(raw_text)
    total_count = len(full_data)
    
    if total_count == 0:
        return []

    # 2. 배치 처리
    BATCH_SIZE = 10
    print(f"🚀 [Category Tagging] 분석 시작 (총 {total_count}개)...")

    for i in range(0, total_count, BATCH_SIZE):
        batch_items = full_data[i : i + BATCH_SIZE]
        batch_contents = [item['content'] for item in batch_items] # content -> paragraph
        
        # ★ await를 붙여서 GPT 응답이 올 때까지 확실히 기다림
        categories_result = await get_categories_from_gpt(batch_contents, client)

        # 결과 합치기
        if len(categories_result) == len(batch_items):
            for idx, cats in enumerate(categories_result):
                # 🔴 중요: 리스트(["interior"])를 문자열("interior")로 변환
                # 만약 ["penalty", "termination"] 처럼 2개면 콤마로 이음
                batch_items[idx]['categories'] = cats if cats else ["normal"]
        else:
            for item in batch_items: 
                item['categories'] = ["normal"]
            
        # ★ 비동기 sleep (서버 전체 멈춤 방지)
        await asyncio.sleep(0.5) 

    print("✅ [Category Tagging] 모든 배치 분석 완료. 결과를 반환합니다.")
    
    # ★ 반복문이 완전히 끝난 후 최종 결과 반환
    return full_data
