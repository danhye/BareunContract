from fastapi import FastAPI, File, UploadFile, Form, BackgroundTasks,HTTPException
from pydantic import BaseModel
import httpx
from typing import List, Dict, Any
import os
from dotenv import load_dotenv 
from rag_output import analyze_contract_with_rag
from category_tagging import process_contract_and_tag

app = FastAPI()
load_dotenv()
# 태그화 마치고 2번쨰 요청 데이터 모델
class ContractRequest(BaseModel):
    input_chunks: List[Dict[str, Any]] 

@app.post("/analyze-file")
async def analyze_contract(background_tasks: BackgroundTasks,
                               file: UploadFile = File(...),
                                contractId: str = Form(...)): #이부분에 ContractRequest지우고 민서님이 요청받을 input 클래스로 대체
    try:
        # 1. API 키 가져오기 (환경변수나 .env에서)
        api_key = os.getenv("GMS_KEY")
        if not api_key:
            raise ValueError("GMS_KEY가 없습니다! .env 파일을 확인해주세요.")
        
        content = await file.read()
        request = content.decode("utf-8")
        
        # 2. 민서님 함수

        clean_data_list = process_contract_and_tag(request, api_key)
        
        print("✅ [Step 1 완료] 깔끔한 데이터 리스트 생성됨. RAG로 넘깁니다.")
        print([clean_data_list[:20]])
        # 3. RAG 함수 실행
        result = analyze_contract_with_rag(clean_data_list[:10], api_key)
        print(result)
        payload = {
            "contractId": contractId,
            "payload": result
        }

        async with httpx.AsyncClient() as client:
             await client.post(
                "http://localhost:8080/api/contracts/callback",
                json=payload,
                timeout=1800.0
             )

        return {"status": "success"}


    except Exception as e:
        raise HTTPException(status_code=500, detail=str(e))