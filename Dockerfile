# =============================================================================
# DukaanVoice Multi-Stage Dockerfile (Java 21 LTS + Spring Boot 3.3.5)
# =============================================================================

# Stage 1: Build the self-contained production JAR
FROM maven:3.9.9-eclipse-temurin-21-alpine AS builder
WORKDIR /workspace

# Copy project files and build
COPY backend/pom.xml backend/
COPY backend/src backend/src

WORKDIR /workspace/backend
RUN mvn clean package -DskipTests -B

# Stage 2: Lightweight, secure JRE 21 runtime
FROM eclipse-temurin:21-jre-alpine AS runner
WORKDIR /app

# Install curl for container healthcheck and tzdata for timezone support
RUN apk add --no-cache curl tzdata

# Run as non-root user for container security
RUN addgroup -S dukaan && adduser -S dukaan -G dukaan

# Copy the built fat JAR containing code, static frontend assets, and Flyway migrations
COPY --from=builder /workspace/backend/target/dukaanvoice-backend-*.jar app.jar
RUN chown -R dukaan:dukaan /app

USER dukaan

EXPOSE 8080

# Container-optimized JVM memory configuration
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75.0 -XX:+UseG1GC -XX:+ExitOnOutOfMemoryError"

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
