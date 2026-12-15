# syntax=docker/dockerfile:1
# =====================================================================
# Sesi 13 - image journal-service untuk Kubernetes (minikube)
#   minikube image build -t journal-service:1.0 --build-opt=build-arg=VERSION=1.0 .
# VERSION masuk ke APP_VERSION -> GET /api/v1/info menunjukkan versi yang sedang melayani
# (bukti rolling update & rollback).
#
# ARTIFACT_STAGE:
#   build    (default) -> jar dibuild di dalam image dari source (lokal / minikube)
#   prebuilt           -> pakai target/extracted hasil build di luar (CI: cache Maven runner,
#                         menghindari unduh ulang semua dependency & HTTP 429 dari Maven Central)
# =====================================================================
ARG ARTIFACT_STAGE=build

# ---- build stage ----
FROM maven:3.10.0-eclipse-temurin-25 AS build
WORKDIR /src
COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2 mvn -q -B dependency:go-offline
COPY src ./src
RUN --mount=type=cache,target=/root/.m2 mvn -q -B package -DskipTests
# Pecah fat jar per layer: dependency (jarang berubah) terpisah dari kode aplikasi
RUN java -Djarmode=tools -jar target/app.jar extract --layers --launcher --destination target/extracted

# ---- prebuilt stage: layer hasil `java -Djarmode=tools -jar target/app.jar extract --layers ...` ----
FROM scratch AS prebuilt
COPY target/extracted/ /src/target/extracted/

# Pilih sumber artifact; stage yang tidak dipakai dilewati BuildKit
FROM ${ARTIFACT_STAGE} AS artifact

# ---- runtime stage (JRE saja, user non-root) ----
FROM eclipse-temurin:25-jre-alpine AS runtime
ARG VERSION=dev
LABEL org.opencontainers.image.title="journal-service" \
      org.opencontainers.image.version="${VERSION}" \
      org.opencontainers.image.source="https://github.com/hendisantika/belajar-sesi13"

WORKDIR /app
RUN addgroup -S app && adduser -S app -G app
COPY --from=artifact --chown=app:app /src/target/extracted/dependencies/ ./
COPY --from=artifact --chown=app:app /src/target/extracted/spring-boot-loader/ ./
COPY --from=artifact --chown=app:app /src/target/extracted/snapshot-dependencies/ ./
COPY --from=artifact --chown=app:app /src/target/extracted/application/ ./
USER app

EXPOSE 8082
# MaxRAMPercentage -> heap mengikuti limits.memory container (hindari OOMKilled)
ENV JAVA_TOOL_OPTIONS="-XX:+UseG1GC -XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError" \
    APP_VERSION="${VERSION}"

ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
