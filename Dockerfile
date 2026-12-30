# syntax=docker/dockerfile:1
# 빌드 단계: JDK로 jar를 만든다(테스트는 CI에서 따로 돌리므로 이미지 빌드에서는 건너뛴다)
FROM eclipse-temurin:17-jdk AS build
WORKDIR /src
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
# 윈도우에서 받은 파일의 줄바꿈(CRLF)이 섞여도 실행되게 한다
RUN sed -i 's/\r$//' gradlew && chmod +x gradlew
COPY src src
RUN --mount=type=cache,target=/root/.gradle ./gradlew --no-daemon bootJar -x test

# 실행 단계: JRE만 담고 비루트 사용자로 실행한다
FROM eclipse-temurin:17-jre
RUN groupadd --system app && useradd --system --gid app --no-create-home app
WORKDIR /app
COPY --from=build /src/build/libs/*-SNAPSHOT.jar app.jar
USER app
EXPOSE 8081
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=60", "-Dfile.encoding=UTF-8", "-jar", "app.jar"]
