# TRY-CATCH Spring Boot 앱 (멀티스테이지: 빌드 → 실행). Oracle A1(ARM64)·x86 모두 동작하는 공식 이미지 사용
FROM eclipse-temurin:17-jdk AS build
WORKDIR /src
COPY gradlew settings.gradle build.gradle ./
COPY gradle ./gradle
RUN chmod +x gradlew && ./gradlew --no-daemon dependencies -q > /dev/null 2>&1 || true
COPY src ./src
RUN ./gradlew --no-daemon bootJar -x test -q

FROM eclipse-temurin:17-jre
WORKDIR /app
ENV TZ=Asia/Seoul
COPY --from=build /src/build/libs/*.jar app.jar
EXPOSE 10000
# 1GB 힙 상한: 같은 서버에서 AI 서버·Caddy와 메모리를 나눠 씀(A1 12GB)
ENTRYPOINT ["java", "-Xmx1g", "-jar", "/app/app.jar"]
