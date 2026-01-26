FROM eclipse-temurin:17-jdk-alpine
WORKDIR /app
# 나중에 팀원이 가져올 파일들
COPY . .
# 일단 실행 권한 주기
RUN chmod +x ./gradlew || true
# 서버 실행 (개발 모드)
CMD ["./gradlew", "bootRun"]