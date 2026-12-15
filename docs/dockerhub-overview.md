# journal-service (belajar-sesi13)

Image lab **Sesi 13 - Kubernetes, Messaging & Hybrid-Cloud Deployment** (Spring Boot Training): service
jurnal akuntansi sederhana (Spring Boot 4, Java 25) dengan **PostgreSQL** dan migrasi **Flyway**, dipakai untuk
belajar Deployment, StatefulSet + PVC, probes, HPA, Ingress, rolling update, dan rollback di Kubernetes.

Source code, manifest Kubernetes, dan panduan lab: https://github.com/hendisantika/belajar-sesi13

## Tag & platform

| Tag | Keterangan |
|-----|------------|
| `latest` | build terbaru dari branch `main` |
| `<nomor run CI>` (mis. `13`) | tag tetap per build; **pakai ini di Kubernetes**, jangan `latest` |

- Multi-arch: **`linux/amd64`** dan **`linux/arm64`** (Mac Apple Silicon jalan native). Tag `11` dan `12` hanya amd64.
- Dibuild dan di-push oleh GitHub Actions hanya setelah lolos unit/integration test (Testcontainers) dan uji
  deploy, rolling update, serta rollback di cluster kind.
- Base image `eclipse-temurin:25-jre-alpine`, jalan sebagai user non-root `app`, port **8082**.
- `GET /api/v1/info` menampilkan tag build di field `version`.

## Quick start (Docker)

Aplikasi butuh PostgreSQL. Skema dan 2 jurnal contoh dibuat otomatis oleh Flyway saat start.

```bash
docker network create journal-net

docker run -d --name journal-db --network journal-net \
  -e POSTGRES_DB=journal_db -e POSTGRES_USER=journal -e POSTGRES_PASSWORD=secret \
  postgres:19-alpine3.24

docker run -d --name journal-app --network journal-net -p 8082:8082 \
  -e DB_URL=jdbc:postgresql://journal-db:5432/journal_db \
  -e DB_USER=journal -e DB_PASS=secret \
  hendisantika/belajar-sesi13:latest

curl localhost:8082/actuator/health/readiness   # {"status":"UP"} (termasuk db)
curl localhost:8082/api/v1/info
curl localhost:8082/api/v1/journals
# Swagger UI: http://localhost:8082/swagger-ui.html (tersedia sejak build 15/12/26 siang; tag lama belum punya)

curl -X POST localhost:8082/api/v1/journals -H 'Content-Type: application/json' -d '{
  "journalDate":"2026-12-15","description":"Pendapatan jasa",
  "lines":[{"accountCode":"1101","debit":2500000},{"accountCode":"4101","credit":2500000}]}'

# Bersih-bersih
docker rm -f journal-app journal-db && docker network rm journal-net
```

## Environment variable

| Variable | Default | Keterangan |
|----------|---------|------------|
| `DB_URL` | `jdbc:postgresql://localhost:5432/journal_db` | JDBC URL PostgreSQL |
| `DB_USER` / `DB_PASS` | `journal` / `secret` | kredensial database (lab) |
| `DB_POOL_SIZE` | `5` | ukuran pool koneksi Hikari per instance |
| `DB_CONNECT_TIMEOUT_MS` | `3000` | DB tidak bisa dihubungi -> gagal cepat, readiness `DOWN` |
| `SERVER_PORT` | `8082` | port HTTP |
| `APP_ENVIRONMENT` | `local` | ditampilkan di `/api/v1/info` |
| `APP_API_KEY` | _(kosong)_ | contoh nilai Secret; ditampilkan ter-mask di `/api/v1/info` |
| `APP_CHAOS_ENABLED` | `false` | aktifkan endpoint chaos untuk latihan probe |
| `SWAGGER_ENABLED` | `true` | `false` mematikan Swagger UI dan `/v3/api-docs` |
| `JAVA_TOOL_OPTIONS` | `-XX:+UseG1GC -XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError` | opsi JVM (heap mengikuti limit memori container) |

## Endpoint

| Method | Path | Keterangan |
|--------|------|------------|
| GET | `/api/v1/info` | versi, environment, hostname/Pod, status Secret |
| GET | `/api/v1/journals` | daftar jurnal |
| GET | `/api/v1/journals/{id}` | detail jurnal |
| POST | `/api/v1/journals` | posting jurnal; debit dan kredit tidak seimbang -> `422` |
| GET | `/actuator/health/liveness` | liveness probe |
| GET | `/actuator/health/readiness` | readiness probe (ikut cek koneksi DB) |
| GET | `/swagger-ui.html` | Swagger UI (dokumentasi interaktif) |
| GET | `/v3/api-docs` | spesifikasi OpenAPI 3.1 (JSON) |
| POST | `/api/v1/chaos/readiness/refuse` \| `/accept`, `/api/v1/chaos/liveness/broken` | lab probe, hanya bila `APP_CHAOS_ENABLED=true` |

## Kubernetes

Manifest lengkap (Namespace, PostgreSQL StatefulSet + PVC, ConfigMap, Secret, Deployment dengan probes dan
resource limits, Service, HPA, Ingress) ada di folder
[`k8s/`](https://github.com/hendisantika/belajar-sesi13/tree/main/k8s). Manifest itu memakai image lokal
minikube `journal-service:<versi>`; untuk memakai image dari Docker Hub:

```bash
kubectl -n accounting set image deploy/journal-service app=hendisantika/belajar-sesi13:13
kubectl -n accounting rollout status deploy/journal-service
kubectl -n accounting rollout undo deploy/journal-service   # kembali ke revisi sebelumnya
```

Migrasi Flyway dibuat backward-compatible (expand/contract), sehingga rollback image tidak merusak data.
