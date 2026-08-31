# syntax=docker/dockerfile:1

FROM maven:3.9.9-eclipse-temurin-21 AS builder
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -DskipTests package

FROM eclipse-temurin:21-jre-alpine AS runner
WORKDIR /app
# su-exec lets the entrypoint prepare a root-owned volume mount and then drop privileges.
RUN apk add --no-cache wget su-exec \
  && addgroup -S resolveai && adduser -S resolveai -G resolveai \
  && mkdir -p /app/data/attachments \
  && chown -R resolveai:resolveai /app
COPY --from=builder /app/target/resolve-ai-backend-1.0.0-SNAPSHOT.jar app.jar
COPY docker-entrypoint.sh /usr/local/bin/docker-entrypoint.sh
RUN chmod +x /usr/local/bin/docker-entrypoint.sh

EXPOSE 8080
# Honours an injected PORT so the same image works locally and on a PaaS.
HEALTHCHECK --interval=10s --timeout=5s --start-period=60s --retries=10 \
  CMD wget -qO- "http://localhost:${PORT:-8080}/actuator/health" | grep -q UP || exit 1
ENTRYPOINT ["/usr/local/bin/docker-entrypoint.sh"]
