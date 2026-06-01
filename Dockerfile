# ApplicationOps Engine — Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
# Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app
#
# ──────────────────────────────────────────────────────────
# ApplicationOps API — Production Docker Image
# ──────────────────────────────────────────────────────────
# Build:  docker build -t appops-api:latest .
# Run:    docker run -p 8081:8081 --env-file .env appops-api:latest
#
# Memory tuning (JVM ergonomics):
#   -XX:MaxRAMPercentage=75.0  → heap = 75% of container limit
#   -XX:InitialRAMPercentage=50.0 → start at 50% of container limit
#   For a 512MB container: heap 256MB → 384MB
#   For a 1GB container:   heap 512MB → 768MB
#   For a 2GB container:   heap 1GB   → 1.5GB
#
# GC tuning:
#   -XX:+UseZGC → Z Garbage Collector (sub-ms pauses, scales to TB heaps)
#   -XX:+ZGenerational → generational ZGC (Java 21+, better throughput)
# ──────────────────────────────────────────────────────────

# ── Build Stage ───────────────────────────────────────────
FROM eclipse-temurin:21-jdk-alpine AS builder

WORKDIR /build
COPY pom.xml .
COPY application-ops-api/pom.xml application-ops-api/
COPY application-ops-core/pom.xml application-ops-core/
COPY application-ops-integration/pom.xml application-ops-integration/

# Download dependencies (layer cache)
RUN --mount=type=cache,target=/root/.m2 \
    mvn -pl application-ops-api -am dependency:go-offline -DskipTests -q

COPY application-ops-api/src application-ops-api/src/
COPY application-ops-core/src application-ops-core/src/
COPY application-ops-integration/src application-ops-integration/src/

RUN --mount=type=cache,target=/root/.m2 \
    mvn -pl application-ops-api package -DskipTests -Dpmd.skip=true -Dspotbugs.skip=true -Dcheckstyle.skip=true -q \
    && mv application-ops-api/target/*.jar app.jar

# ── Runtime Stage ─────────────────────────────────────────
FROM eclipse-temurin:21-jre-alpine

# Non-root user (security best practice)
RUN addgroup -S appops && adduser -S appops -G appops

WORKDIR /app

# JVM flags for containerized production (see top of file for tuning guide)
COPY --from=builder /build/app.jar app.jar

# Create tmp dir with correct permissions
RUN mkdir -p /tmp/appops && chown -R appops:appops /tmp/appops

USER appops

# Health check via Spring Boot Actuator
HEALTHCHECK --interval=30s --timeout=5s --retries=3 --start-period=60s \
    CMD wget -qO- http://localhost:8081/actuator/health || exit 1

EXPOSE 8081

# ── JVM Options ───────────────────────────────────────────
# -XX:MaxRAMPercentage=75.0: heap = 75% of container memory limit
# -XX:+UseZGC: Z Garbage Collector (low latency)
# -XX:+ZGenerational: Generational ZGC (Java 21+)
# -XX:ActiveProcessorCount: set explicitly for consistent GC across CPU limits
# -Xlog:gc*:info: GC logging to stdout (structured, low overhead)
ENTRYPOINT ["java", \
    "-XX:MaxRAMPercentage=75.0", \
    "-XX:InitialRAMPercentage=50.0", \
    "-XX:+UseZGC", \
    "-XX:+ZGenerational", \
    "-XX:ActiveProcessorCount=4", \
    "-Xlog:gc*:info:stdout:time,level,tags", \
    "-Djava.security.egd=file:/dev/./urandom", \
    "-jar", "app.jar"]
