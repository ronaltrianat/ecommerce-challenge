# syntax=docker/dockerfile:1

# ---- build: compile, test-free package, split the jar into cache-friendly layers ----
FROM eclipse-temurin:25-jdk AS build
WORKDIR /workspace
COPY .mvn .mvn
COPY mvnw pom.xml ./
# Dependencies first: this layer is reused until pom.xml changes.
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q dependency:go-offline
COPY src src
COPY config config
# Tests, coverage and static analysis run in CI (and locally with ./mvnw verify); the image build only packages.
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q -DskipTests -Djacoco.skip=true -Dcheckstyle.skip=true -Dspotbugs.skip=true package \
 && mkdir -p /out && java -Djarmode=tools -jar target/*.jar extract --layers --destination /out
COPY docker/HealthCheck.java docker/HealthCheck.java
RUN javac -d /out/hc docker/HealthCheck.java

# ---- runtime: JRE only, non-root ----
FROM eclipse-temurin:25-jre
# Apply OS security fixes newer than the base image; remove the unused Go helper (pebble) that ships with it.
RUN apt-get update && apt-get upgrade -y --no-install-recommends && rm -rf /var/lib/apt/lists/* && rm -f /usr/bin/pebble
RUN useradd --system --uid 10001 --no-create-home --shell /usr/sbin/nologin app
WORKDIR /application
# Least-changing layers first, so a code change only rebuilds the last (small) one.
COPY --from=build /out/dependencies/ ./
COPY --from=build /out/spring-boot-loader/ ./
COPY --from=build /out/snapshot-dependencies/ ./
COPY --from=build /out/application/ ./
COPY --from=build /out/hc /hc
USER 10001
EXPOSE 8080
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
HEALTHCHECK --interval=15s --timeout=5s --start-period=60s --retries=5 CMD ["java", "-cp", "/hc", "HealthCheck"]
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar $(ls /application/*.jar | head -n 1)"]
