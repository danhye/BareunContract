# ai/test_logic.py
import os
import json
from dotenv import load_dotenv

# 우리가 만든 핵심 함수 가져오기
from rag_output import analyze_contract_with_rag

# 환경변수 로드 (API 키 가져오기 위해)
load_dotenv()

def run_test():
    # 1. API 키 확인
    api_key = os.getenv("GMS_KEY") # .env에 저장된 키 이름 확인!
    if not api_key:
        print("❌ 에러: .env 파일에서 GMS_KEY를 찾을 수 없습니다.")
        return

    # 2. 가짜 데이터 만들기 (백엔드에서 이렇게 보낸다고 가정)
    # 테스트하고 싶은 '독소 조항' 내용을 여기에 적으세요.
    dummy_input = [
        {
            "cid": "test_case_001",
            "content": "가맹점사업자가 계약을 중도 해지할 경우, 잔여 계약 기간에 해당하는 예상 매출액의 300%를 위약금으로 즉시 지급해야 하며, 이는 어떠한 경우에도 감액될 수 없다.",
            "categories": ["penalty"] # 'penalty' 태그가 중요! (DB 필터링용)
        },
        {
            "cid": "test_case_002",
            "content": "본사는 점포 시설 공사(인테리어) 비용을 전액 가맹점주에게 부담시키며, 시공 업체는 반드시 본사가 지정한 업체만을 이용해야 한다.",
            "categories": ["interior"]
        }
    ]

    print("🔍 분석 시작... (DB 검색 + LLM 호출 중)")
    
    # 3. 함수 실행 (main.py 거치지 않고 직접 호출)
    try:
        result = analyze_contract_with_rag(dummy_input, api_key)
        
        # 4. 결과 출력 (보기 좋게)
        print("\n" + "="*50)
        print("✅ 분석 결과 도착!")
        print("="*50)
        
        # JSON 예쁘게 출력
        print(json.dumps(result, ensure_ascii=False, indent=2))
        
    except Exception as e:
        print(f" 실행 중 에러 발생: {e}")

if __name__ == "__main__":
    run_test()