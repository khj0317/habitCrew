# 배포용 백엔드 이미지 (Render 등). 빌드: docker build -t habitcrew-api backend
# 1) 빌드 단계: Gradle로 실행 가능한 jar를 만든다 (테스트는 CI에서 이미 돌렸으므로 생략)
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
# 의존성 다운로드를 소스와 분리해 캐시한다 (소스만 바뀌면 이 단계는 다시 하지 않는다)
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
RUN chmod +x gradlew && ./gradlew dependencies --no-daemon -q > /dev/null
COPY src src
RUN ./gradlew bootJar --no-daemon -q

# 2) 실행 단계: JRE만 담은 작은 이미지
FROM eclipse-temurin:21-jre
# 체험용 샘플 사진에 글자를 그리려면 글꼴이 필요하다
RUN apt-get update \
 && apt-get install -y --no-install-recommends fontconfig fonts-dejavu-core \
 && rm -rf /var/lib/apt/lists/* \
 && useradd --system --uid 10001 app
USER app
WORKDIR /app
COPY --from=build /app/build/libs/app.jar app.jar

# 무료 서버(메모리 512MB)에 맞춘 JVM 설정
# - 힙은 컨테이너 메모리의 60%, 나머지는 메타스페이스·스레드 스택·코드 캐시
# - 작은 힙에는 SerialGC가 메모리를 가장 적게 쓴다
# - TieredStopAtLevel=1: 최적화를 덜 하는 대신 시작이 빠르고 메모리를 덜 쓴다 (잠들었다 깨어날 때 유리)
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=60 -XX:+UseSerialGC -Xss512k -XX:ReservedCodeCacheSize=48m -XX:MaxMetaspaceSize=150m -XX:TieredStopAtLevel=1 -Djava.awt.headless=true" \
    SPRING_PROFILES_ACTIVE=prod
EXPOSE 8090
ENTRYPOINT ["java", "-jar", "app.jar"]
