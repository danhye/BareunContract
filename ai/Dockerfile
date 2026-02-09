# FROM python:3.9-slim
# WORKDIR /app
# # 나중에 팀원이 가져올 파일들
# COPY . .
# # 라이브러리 설치 (파일이 있을 때만)
# RUN if [ -f requirements.txt ]; then pip install -r requirements.txt; fi
# # 서버 실행
# CMD ["uvicorn", "main:app", "--host", "0.0.0.0", "--port", "8000", "--reload"]

# 1. 파이썬 환경 준비
FROM python:3.11-slim

# 2. ai 폴더 안에서 작업하겠다 선언
WORKDIR /app

# 3. 준비물 설치
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

# 4. 내 코드 복사
COPY . .

# 5. 서버 실행 (8000번 포트 열기)
CMD ["uvicorn", "category_tagging:app", "--host", "0.0.0.0", "--port", "8000", "--reload"]
