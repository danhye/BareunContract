import os
import httpx  # requests 대신 httpx 사용
from dotenv import load_dotenv
from qdrant_client import QdrantClient

load_dotenv()

# 1. Qdrant 연결
# (참고: QdrantClient는 동기 방식이지만, 로컬 DB 검색은 매우 빨라서 일단 그대로 둬도 괜찮습니다)
QDRANT_HOST = os.getenv("QDRANT_HOST", "localhost")
QDRANT_PORT = 6333
COLLECTION_NAME = "toxic_contracts"

client = QdrantClient(host=QDRANT_HOST, port=QDRANT_PORT)

# 2. SSAFY OpenAI Proxy 설정
GMS_KEY = os.getenv("GMS_KEY")
EMBEDDING_URL = "https://gms.ssafy.io/gmsapi/api.openai.com/v1/embeddings"


# ★ async def로 변경
async def get_embedding(text: str):
    """
    SSAFY GMS 프록시를 통해 텍스트를 벡터(3072차원)로 변환 (비동기)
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
    
    # ★ httpx 비동기 요청 사용
    try:
        async with httpx.AsyncClient() as http_client:
            response = await http_client.post(EMBEDDING_URL, headers=headers, json=payload, timeout=30.0)
            response.raise_for_status()
            data = response.json()
            return data["data"][0]["embedding"]
            
    except Exception as e:
        print(f"Embedding Error: {e}")
        return []
