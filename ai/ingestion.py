# ai/ingestion.py
import json
import os
import uuid
import glob
import asyncio
from typing import Dict, Any
from qdrant_client import models
from database import client, get_embedding, COLLECTION_NAME
os.environ["OPENAI_API_KEY"] = "S14P12A701-b8635e8d-85a0-47bd-b98d-f77d396b4ee3"
os.environ["OPENAI_API_BASE"] = "https://gms.ssafy.io/gmsapi/api.openai.com/v1"

DATA_DIR = "./data"

def normalize_data(raw_item: Dict[str, Any], filename: str) -> Dict[str, Any]:
    origin_id = raw_item.get("id")
    text_content = raw_item.get("text", "") or raw_item.get("content", "")
    raw_meta = raw_item.get("metadata", {})
    
    # [수정 1] doc_type이 없으면 type(law_exam.json용)을 확인
    doc_type = raw_meta.get("doc_type") or raw_meta.get("type", "unknown")
    
    raw_cat = raw_meta.get("category") or raw_item.get("category")
    
    final_category = []
    
    if raw_cat is None:
        final_category = ["uncategorized"]
    elif isinstance(raw_cat, list):
        final_category = raw_cat
    elif isinstance(raw_cat, str):
        final_category = [raw_cat]
    else:
        final_category = [str(raw_cat)]
        
    payload = {
        "source_file": filename,
        "origin_id": origin_id,
        "doc_type": doc_type,
        "category": final_category,
        "reference": "",
        "result": None,
        # law_id 등 추가 메타데이터를 저장할 공간 확보
        "law_id": raw_meta.get("law_id", None) 
    }

    # [수정 2] 독소조항 예시(toxic_example) 정규화 로직 추가
    if doc_type == "toxic_example":
        # 예: "제24조(조정조서의 작성과 그 효력)"
        law_name = raw_meta.get("law_name", "관련 법령 미상")
        payload["reference"] = f"독소조항 예시 - {law_name}"
        
    elif doc_type == "precedent":
        payload["reference"] = raw_meta.get("refer", "출처 미상")
        payload["result"] = raw_meta.get("result", "unknown")
        
    elif doc_type == "law":
        payload["reference"] = raw_meta.get("source_title", "법령 정보 없음")
        
    elif doc_type == "standard":
        article = raw_meta.get("article_num", "")
        payload["reference"] = f"표준계약서 {article}" if article else "표준계약서"
        
    else:
        payload["reference"] = filename

    payload["text"] = text_content

    return {
        "id": origin_id if origin_id else str(uuid.uuid4()),
        "text": text_content,
        "payload": payload
    }

def init_db():
    # 기존 컬렉션이 있다면 삭제 후 재생성 (테스트 단계이므로 초기화)
    if client.collection_exists(COLLECTION_NAME):
        client.delete_collection(COLLECTION_NAME)
        print("기존컬랙션 삭제 완료")

    client.create_collection(
        collection_name=COLLECTION_NAME,
        vectors_config=models.VectorParams(
            size=3072, # OpenAI embedding size (만약 다른 모델 쓰면 3072 등으로 변경)
            distance=models.Distance.COSINE
        )
    )

async def run_ingestion():
    if not os.path.exists(DATA_DIR):
        print(f"Directory {DATA_DIR} not found.")
        return

    files = glob.glob(os.path.join(DATA_DIR, "*.json"))
    print(f"Found {len(files)} files to ingest.")

    total_uploaded = 0

    for file_path in files:
        filename = os.path.basename(file_path)
        if filename=="laws.json" or filename=="precedents.json":
            continue
        print(f"Processing {filename}...")
        

        try:
            with open(file_path, "r", encoding="utf-8") as f:
                file_content = f.read()
                if not file_content.strip():
                    continue
                    
                data = json.loads(file_content)
                items = data if isinstance(data, list) else [data]
                
                points_batch = []
                
                for item in items:
                    try:
                        normalized = normalize_data(item, filename)
                        
                        
                        text = normalized["text"]
                        
                        if not text.strip(): continue

                        vector = await get_embedding(text)
                        
                        if not vector: 
                            continue

                        # ID 생성 (deterministic)
                        point_id = str(uuid.uuid5(uuid.NAMESPACE_DNS, str(normalized["id"]) + text[:20]))

                        points_batch.append(models.PointStruct(
                            id=point_id,
                            vector=vector,
                            payload=normalized["payload"]
                        ))
                    except Exception as inner_e:
                        print(f"Item error in {filename}: {inner_e}")

                if points_batch:
                    client.upsert(collection_name=COLLECTION_NAME, points=points_batch)
                    total_uploaded += len(points_batch)
                    print(f"Uploaded {len(points_batch)} points from {filename}")

        except json.JSONDecodeError:
            print(f"Error: {filename} is not a valid JSON file.")
        except Exception as e:
            print(f"Error processing {filename}: {e}")

    print(f"Ingestion complete. Total documents: {total_uploaded}")

if __name__ == "__main__":
    # DB 초기화는 필요에 따라 주석 처리 가능 (데이터 누적을 원하면 init_db() 주석 처리)
    init_db()
    asyncio.run(run_ingestion())
