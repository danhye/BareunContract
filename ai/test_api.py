# ai/test_logic.py
import os
import json
import asyncio  # ★ 필수: 비동기 실행을 위한 라이브러리
from dotenv import load_dotenv

# 우리가 만든 핵심 함수 가져오기
from rag_output import analyze_contract_with_rag # 파일명이 contract_analyzer.py라면 수정 필요

# 환경변수 로드
load_dotenv()

# ★ 1. 함수를 async로 변경
async def run_test():
    # 1. API 키 확인
    api_key = os.getenv("GMS_KEY")
    if not api_key:
        print("❌ 에러: .env 파일에서 GMS_KEY를 찾을 수 없습니다.")
        return

    # 2. 테스트 데이터 준비
    # (사용자님이 주신 실제 데이터 예시 적용)
    real_input_sample = [
    {
        'cid': '1e16ca60-f0e4-45b3-ac2d-b04b801ecc37', 
        'article': '제53조(예상매출액등의제공사실확인) ③', 
        'content': '본 계약서에 첨부된 예상매출액 자료와 같습니다.', 
        'categories': ['false_info']
    }, 
    {
        'cid': '1e16ca60-f0e4-45b3-ac2d-b04b801ecc37', 
        'article': '제53조(예상매출액등의제공사실확인) ③', 
        'content': '③본사가 제공한 예상매출액 산정서는 브랜드의 표준경영목표치를 제시한 것이며, 가맹점사업자는 이를 수익보장약정으로 간주하지 않는다.', 
        'categories': ['false_info']
    }, 
    {
        'cid': '2591d34c-dd9e-4e86-ba8f-1a5dfe128500', 
        'article': '제53조(예상매출액등의제공사실확인) ④', 
        'content': '④실제 상권 유동인구 및 경쟁 점포 조사는 점주가 직접 수행하여 결론을 내린 것으로 간주하며, 본사 자료의 오류를 이유로 손해배상을 청구하지 않는다.', 
        'categories': ['false_info', 'penalty']
    }
]
    print("🔍 [Test] 분석 시작... (DB 검색 + LLM 호출)")
    
    try:
        # ★ 2. await를 붙여서 비동기 함수 호출
        result = await analyze_contract_with_rag(real_input_sample, api_key)
        
        print("\n" + "="*50)
        print("✅ 분석 결과 도착!")
        print("="*50)
        
        # JSON 예쁘게 출력
        print(json.dumps(result, ensure_ascii=False, indent=2))
        
    except Exception as e:
        print(f"❌ 실행 중 에러 발생: {e}")

if __name__ == "__main__":
    # ★ 3. asyncio.run()으로 비동기 함수 실행
    asyncio.run(run_test())