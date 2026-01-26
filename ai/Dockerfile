FROM python:3.9-slim
WORKDIR /app
# 나중에 팀원이 가져올 파일들
COPY . .
# 라이브러리 설치 (파일이 있을 때만)
RUN if [ -f requirements.txt ]; then pip install -r requirements.txt; fi
# 서버 실행
CMD ["uvicorn", "main:app", "--host", "0.0.0.0", "--port", "8000", "--reload"]