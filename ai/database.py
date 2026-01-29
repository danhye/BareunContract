# ai/database.py
import os
import requests
from dotenv import load_dotenv
from qdrant_client import QdrantClient

load_dotenv()  # .env 파일 로드

# 1. Qdrant 연결 (Docker 환경 고려)
QDRANT_HOST = os.getenv("QDRANT_HOST", "localhost")
QDRANT_PORT = 6333
COLLECTION_NAME = "toxic_contracts" # 보내주신 코드의 컬렉션 이름 사용

# 클라이언트 생성
client = QdrantClient(host=QDRANT_HOST, port=QDRANT_PORT)

# 2. SSAFY OpenAI Proxy 설정
GMS_KEY = os.getenv("GMS_KEY")
EMBEDDING_URL = "https://gms.ssafy.io/gmsapi/api.openai.com/v1/embeddings"

def get_embedding(text: str):
    """
    SSAFY GMS 프록시를 통해 텍스트를 벡터(3072차원)로 변환
    """
    if not text:
        return []

    headers = {
        "Content-Type": "application/json",
        "Authorization": f"Bearer {GMS_KEY}"
    }
    
    payload = {
        "model": "text-embedding-3-large",
        "input": text
    }
    
    try:
        response = requests.post(EMBEDDING_URL, headers=headers, json=payload)
        response.raise_for_status()
        data = response.json()
        return data["data"][0]["embedding"]
    except Exception as e:
        print(f"Embedding Error: {e}")
        return []