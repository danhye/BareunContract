# ai/ingestion.py
import json
import os
import uuid
import glob
import asyncio
from typing import Dict, Any
from qdrant_client import models
from database import client, get_embedding, COLLECTION_NAME

DATA_DIR = "./data"

def normalize_data(raw_item: Dict[str, Any], filename: str) -> Dict[str, Any]:
    origin_id = raw_item.get("id")
    text_content = raw_item.get("text", "") or raw_item.get("content", "")
    raw_meta = raw_item.get("metadata", {})
    
    doc_type = raw_meta.get("doc_type", "unknown")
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
        "result": None
    }

    if doc_type == "precedent":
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
    if client.collection_exists(COLLECTION_NAME):
        client.delete_collection(COLLECTION_NAME)

    client.create_collection(
        collection_name=COLLECTION_NAME,
        vectors_config=models.VectorParams(
            size=3072, 
            distance=models.Distance.COSINE
        )
    )

async def run_ingestion():
    if not os.path.exists(DATA_DIR):
        return

    files = glob.glob(os.path.join(DATA_DIR, "*.json"))

    total_uploaded = 0

    for file_path in files:
        filename = os.path.basename(file_path)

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

                        point_id = str(uuid.uuid5(uuid.NAMESPACE_DNS, str(normalized["id"]) + text[:20]))

                        points_batch.append(models.PointStruct(
                            id=point_id,
                            vector=vector,
                            payload=normalized["payload"]
                        ))
                    except Exception as inner_e:
                        print(f"Item error: {inner_e}")

                if points_batch:
                    client.upsert(collection_name=COLLECTION_NAME, points=points_batch)
                    total_uploaded += len(points_batch)

        except json.JSONDecodeError:
            print(f"Error: {filename} is not a valid JSON file.")
        except Exception as e:
            print(f"Error processing {filename}: {e}")

if __name__ == "__main__":
    init_db()
    asyncio.run(run_ingestion())
