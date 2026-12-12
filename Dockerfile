FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /src
COPY server/ ./server/
RUN chmod +x server/gradlew && ./server/gradlew -p server bootJar --no-daemon \
    && cp server/build/libs/minimarket-*.jar /src/app.jar

# 保留 Alpine 的 shell／wget，供可調埠號的健康檢查使用。
FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S -g 10001 minimarket \
    && adduser -S -D -H -u 10001 -G minimarket minimarket
WORKDIR /app
COPY --from=build --chown=10001:10001 /src/app.jar ./app.jar
ENV SPRING_PROFILES_ACTIVE=production \
    APP_PORT=8140 \
    JAVA_TOOL_OPTIONS="-XX:InitialRAMPercentage=20.0 -XX:MaxRAMPercentage=60.0 -XX:+ExitOnOutOfMemoryError"
USER 10001:10001
EXPOSE 8140
HEALTHCHECK --interval=30s --timeout=5s --start-period=90s --retries=3 \
    CMD wget -q -O /dev/null "http://127.0.0.1:${APP_PORT:-8140}/actuator/health" || exit 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
