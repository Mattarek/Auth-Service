# syntax=docker/dockerfile:1

# ---- build stage: full JDK + Maven, thrown away after the build ----
FROM eclipse-temurin:25-jdk AS build
WORKDIR /workspace

# dependencies first: this layer is rebuilt only when pom.xml changes, not on every code change
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -ntp -q dependency:go-offline

COPY src/ src/
# tests run in CI (they need Docker for Testcontainers), the image build only packages the jar
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -ntp -q -DskipTests package \
    && cp target/auth-service-*.jar app.jar \
    && java -Djarmode=tools -jar app.jar extract --destination extracted

# ---- runtime stage: JRE only, no Maven, no source code ----
FROM eclipse-temurin:25-jre

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && useradd --system --no-create-home --shell /usr/sbin/nologin app

WORKDIR /app
# libraries change rarely, our code often: two layers, so a code change rebuilds only the small app.jar layer
COPY --from=build /workspace/extracted/lib/ lib/
COPY --from=build /workspace/extracted/app.jar app.jar

USER app
EXPOSE 8080 8081

HEALTHCHECK --interval=10s --timeout=3s --start-period=60s --retries=3 \
    CMD curl -fsS http://localhost:8081/actuator/health/liveness || exit 1

# the JVM sizes its heap from the container memory limit, not from the host RAM
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
