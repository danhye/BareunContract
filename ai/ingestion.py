# ai/ingestion.py
import json
import os
import uuid
import glob
from typing import Dict, Any
from qdrant_client import models
from database import client, get_embedding, COLLECTION_NAME

DATA_DIR = "./data"  # 데이터 폴더 위치

# =========================================================
# [핵심] 보내주신 데이터 표준화 로직 (그대로 사용)
# =========================================================
def normalize_data(raw_item: Dict[str, Any], filename: str) -> Dict[str, Any]:
    origin_id = raw_item.get("id")
    text_content = raw_item.get("text", "") or raw_item.get("content", "") # content 필드 대응 추가
    raw_meta = raw_item.get("metadata", {})
    
    doc_type = raw_meta.get("doc_type", "unknown")
    raw_cat = raw_meta.get("category") or raw_item.get("category") # 메타 또는 최상위에서 찾기
    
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
        "category": final_category, # ★ 필터링에 사용될 핵심 필드
        "reference": "",
        "result": None
    }

    # 유형별 처리 로직
    if doc_type == "precedent":
        payload["reference"] = raw_meta.get("refer", "출처 미상")
        payload["result"] = raw_meta.get("result", "unknown")
    elif doc_type == "law":
        payload["reference"] = raw_meta.get("source_title", "법령 정보 없음")
    elif doc_type == "standard":
        article = raw_meta.get("article_num", "")
        payload["reference"] = f"표준계약서 {article}" if article else "표준계약서"
    else:
        # 일반 데이터 등
        payload["reference"] = filename

    payload["text"] = text_content

    return {
        "id": origin_id if origin_id else str(uuid.uuid4()),
        "text": text_content,
        "payload": payload
    }

# =========================================================
# DB 초기화 및 적재
# =========================================================
def init_db():
    if client.collection_exists(COLLECTION_NAME):
        client.delete_collection(COLLECTION_NAME)
        print(f"Deleted collection: {COLLECTION_NAME}")

    # ★ 중요: text-embedding-3-large는 3072차원입니다!
    client.create_collection(
        collection_name=COLLECTION_NAME,
        vectors_config=models.VectorParams(
            size=3072, 
            distance=models.Distance.COSINE
        )
    )
    print(f"Created collection: {COLLECTION_NAME} (size=3072)")

def run_ingestion():
    if not os.path.exists(DATA_DIR):
        print(f"Error: '{DATA_DIR}' folder not found.")
        return

    files = glob.glob(os.path.join(DATA_DIR, "*.json"))
    print(f"Found {len(files)} files.")

    total_uploaded = 0

    for file_path in files:
        filename = os.path.basename(file_path)
        try:
            with open(file_path, "r", encoding="utf-8") as f:
                data = json.load(f)
                items = data if isinstance(data, list) else [data]
                
                points_batch = []
                
                for item in items:
                    normalized = normalize_data(item, filename)
                    text = normalized["text"]
                    
                    if not text.strip(): continue

                    # 임베딩 생성 (API 호출)
                    vector = get_embedding(text)
                    if not vector: continue

                    # ID 생성 (uuid5로 일관성 유지)
                    point_id = str(uuid.uuid5(uuid.NAMESPACE_DNS, str(normalized["id"]) + text[:20]))

                    points_batch.append(models.PointStruct(
                        id=point_id,
                        vector=vector,
                        payload=normalized["payload"]
                    ))

                if points_batch:
                    client.upsert(collection_name=COLLECTION_NAME, points=points_batch)
                    total_uploaded += len(points_batch)
                    print(f"Uploaded {len(points_batch)} items from {filename}")

        except Exception as e:
            print(f"Error processing {filename}: {e}")

    print(f"\nDone! Total {total_uploaded} items uploaded.")

if __name__ == "__main__":
    init_db()
    run_ingestion()