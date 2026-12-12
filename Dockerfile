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
# 힙 상한 기본 1GB(A1 12GB 기준). 작은 서버에서는 server.vars 의 JAVA_OPTS 로 낮춘다(예: -Xmx384m)
ENTRYPOINT ["sh", "-c", "exec java ${JAVA_OPTS:--Xmx1g} -jar /app/app.jar"]
