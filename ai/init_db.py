# ai/init_db.py

from database import client, COLLECTION_NAME
from qdrant_client import models

def init_collection():
    print(f"🛠️ Qdrant 컬렉션 초기화 시작: {COLLECTION_NAME}")

    # 1. 이미 있는지 확인
    if client.collection_exists(collection_name=COLLECTION_NAME):
        print(f"⚠️ 이미 '{COLLECTION_NAME}' 컬렉션이 존재합니다. (생성 건너뜀)")
        return

    # 2. 없으면 생성 (책장 조립)
    # text-embedding-3-large 모델의 차원수는 3072입니다.
    try:
        client.create_collection(
            collection_name=COLLECTION_NAME,
            vectors_config=models.VectorParams(
                size=3072,  # ★ 중요: 임베딩 모델 차원수와 일치해야 함
                distance=models.Distance.COSINE
            )
        )
        print(f"🎉 성공! '{COLLECTION_NAME}' 컬렉션이 생성되었습니다.")
    except Exception as e:
        print(f"❌ 생성 실패: {e}")

if __name__ == "__main__":
    init_collection()