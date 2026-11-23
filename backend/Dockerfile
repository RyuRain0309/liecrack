# 백엔드 이미지: JDK로 빌드 → JRE로 실행
# 단독 실행: docker build -t honest-investigator-backend . && docker run -p 8080:8080 honest-investigator-backend
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
# 의존성 레이어 캐시
RUN ./gradlew --no-daemon -q dependencies > /dev/null
COPY src src
# 테스트는 로컬/CI에서 ./gradlew test 로 실행한다
RUN ./gradlew --no-daemon -q bootJar -x test

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 10001 app
COPY --from=build /app/build/libs/app.jar app.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
