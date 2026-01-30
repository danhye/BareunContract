import requests
import json
import os

# 1. 보낼 파일 이름 (사용자님 파일명으로 확인하세요!)
FILENAME = "llm_payload_context_v16.txt" # 또는 "20_toxic_data.txt" 등 실제 파일명

# 2. 파일 읽기
if not os.path.exists(FILENAME):
    print(f"❌ 오류: '{FILENAME}' 파일이 없습니다. 파일명을 확인해주세요.")
    exit()

with open(FILENAME, "r", encoding="utf-8") as f:
    contract_text = f.read()

# 3. 서버로 전송 (FastAPI가 켜져 있어야 함)
url = "http://localhost:8000/analyze"
data = {"text": contract_text}

print(f"🚀 서버({url})로 데이터 전송 시작! (데이터 크기: {len(contract_text)}자)")

try:
    response = requests.post(url, json=data)
    
    # 4. 결과 출력
    if response.status_code == 200:
        print("\n✅ [성공] 서버 응답 결과:")
        # 결과가 너무 길면 앞부분만 출력하고 파일로 저장
        result_json = response.json()
        print(json.dumps(result_json, indent=2, ensure_ascii=False)[:500] + "\n... (생략) ...")
        
        # 결과를 파일로 저장해서 확인
        with open("final_result.json", "w", encoding="utf-8") as outfile:
            json.dump(result_json, outfile, indent=2, ensure_ascii=False)
        print("\n🎉 전체 결과는 'final_result.json' 파일에 저장되었습니다!")
        
    else:
        print(f"\n❌ [실패] 에러 코드: {response.status_code}")
        print("에러 내용:", response.text)

except Exception as e:
    print(f"\n❌ [연결 실패] 서버가 켜져 있나요? 에러: {e}")