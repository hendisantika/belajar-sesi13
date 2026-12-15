# belajar-sesi13

[![CI](https://github.com/hendisantika/belajar-sesi13/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/hendisantika/belajar-sesi13/actions/workflows/ci.yml)
[![Docker Image Version](https://img.shields.io/docker/v/hendisantika/belajar-sesi13?sort=date&logo=docker&label=docker%20hub)](https://hub.docker.com/r/hendisantika/belajar-sesi13/tags)
[![Docker Image Size](https://img.shields.io/docker/image-size/hendisantika/belajar-sesi13/latest?logo=docker)](https://hub.docker.com/r/hendisantika/belajar-sesi13)
[![Docker Pulls](https://img.shields.io/docker/pulls/hendisantika/belajar-sesi13?logo=docker)](https://hub.docker.com/r/hendisantika/belajar-sesi13)

**Sesi 13 - Kubernetes, Messaging & Hybrid-Cloud Deployment** (Spring Boot Training, Modul 03)

Versi belajar yang sengaja disederhanakan: **satu service (`journal-service`) + PostgreSQL**. Fokusnya
Kubernetes: Deployment, StatefulSet + PVC, Service, ConfigMap, Secret, probes, resource requests/limits, HPA,
Ingress, rolling update, dan rollback **tanpa mengubah data jurnal**. Skema database dikelola **Flyway**.

Messaging (Kafka) dan hybrid cloud dibahas sebagai **catatan desain**: lihat
[docs/design-note-messaging-hybrid-cloud.md](docs/design-note-messaging-hybrid-cloud.md).

## Isi repository

```
src/                      journal-service (Spring Boot 4.2, Java 25, JPA), port 8082
src/main/resources/db/migration/   migrasi Flyway: Vx_DDMMYYYY_HHMM__deskripsi.sql
compose.yaml              PostgreSQL untuk dev lokal (bukan untuk Kubernetes)
Dockerfile                multi-stage, JRE non-root, VERSION -> APP_VERSION
k8s/
  00-namespace.yaml           namespace accounting
  journal-config.yaml         ConfigMap journal-config (DB_URL, ...) + Secret journal-secret
  journal-deployment.yaml     Deployment 2 replika, initContainer tunggu DB, probes, requests/limits
  journal-service.yaml        Service ClusterIP :80 -> :8082
  journal-hpa.yaml            HPA 2-6 replika, CPU 70%
  ingress.yaml                accounting.local: /api/v1, Swagger UI, /v3/api-docs -> journal-service
  postgres-secret-service.yaml Secret postgres-secret + headless Service postgres
  postgres-statefulset.yaml   StatefulSet postgres + PVC 2Gi (volumeClaimTemplates)
scripts/                  01..06: minikube, build image, deploy, rollout/rollback, probe, data persisten
docs/evidence/            output asli dari minikube (endpoint deployment evidence)
```

## Endpoint

| Method | Path                              | Keterangan                                                          |
|--------|-----------------------------------|---------------------------------------------------------------------|
| GET    | `/api/v1/info`                    | versi, environment (ConfigMap), nama Pod, Secret terpasang (masked) |
| GET    | `/api/v1/journals`                | daftar jurnal (2 data contoh dari Flyway V2)                        |
| GET    | `/api/v1/journals/{id}`           | detail jurnal                                                       |
| POST   | `/api/v1/journals`                | posting jurnal; tidak seimbang -> 422                               |
| POST   | `/api/v1/chaos/readiness/refuse`  | lab: readiness DOWN (Pod keluar dari Service)                       |
| POST   | `/api/v1/chaos/readiness/accept`  | lab: readiness UP lagi                                              |
| POST   | `/api/v1/chaos/liveness/broken`   | lab: liveness DOWN (container di-restart kubelet)                   |
| GET    | `/actuator/health/{liveness,readiness}` | probe Kubernetes (readiness ikut cek DB)                      |
| GET    | `/swagger-ui.html`                | Swagger UI (dokumentasi interaktif + "Try it out")                  |
| GET    | `/v3/api-docs`                    | spesifikasi OpenAPI 3.1 (JSON); `/v3/api-docs.yaml` untuk YAML      |

Endpoint chaos hanya aktif bila `APP_CHAOS_ENABLED=true`.

```bash
curl -X POST localhost:8082/api/v1/journals -H 'Content-Type: application/json' -d '{
  "journalDate":"2026-12-15","description":"Pendapatan jasa",
  "lines":[{"accountCode":"1101","debit":2500000},{"accountCode":"4101","credit":2500000}]}'
```

### Swagger UI / OpenAPI

Dokumentasi API dibuat otomatis oleh [springdoc-openapi](https://springdoc.org) dari controller:

| Jalankan di | Buka |
|-------------|------|
| lokal (`./mvnw spring-boot:run`) / `docker run -p 8082:8082` | http://localhost:8082/swagger-ui.html |
| minikube (port-forward) | `kubectl -n accounting port-forward svc/journal-service 8082:80`, lalu http://localhost:8082/swagger-ui.html |
| minikube (Ingress) | `minikube tunnel` + `/etc/hosts`, lalu http://accounting.local/swagger-ui.html (lihat di bawah) |

- Versi di Swagger UI = `APP_VERSION`, jadi terlihat berubah saat rolling update / rollback.
- Hanya `/api/**` yang didokumentasikan; endpoint chaos muncul hanya bila `APP_CHAOS_ENABLED=true`.
- Lewat Ingress `accounting.local` (path `/api/v1`, `/swagger-ui.html`, `/swagger-ui`, `/v3/api-docs`): jalankan
  `minikube tunnel`, tambahkan `127.0.0.1 accounting.local` ke `/etc/hosts` (Linux: `$(minikube ip) accounting.local`),
  lalu buka http://accounting.local/swagger-ui.html. "Try it out" langsung memanggil API lewat Ingress yang sama.
  Tanpa edit `/etc/hosts`: `curl -H "Host: accounting.local" http://127.0.0.1/v3/api-docs`.
- `/actuator/*` sengaja tidak diekspos lewat Ingress (probe dipanggil kubelet langsung ke Pod).
- Matikan Swagger UI dan `/v3/api-docs` dengan `SWAGGER_ENABLED=false` (mis. di production): keduanya jadi 404.

## Database & Flyway

- Skema dan data contoh dibuat oleh migrasi Flyway di `src/main/resources/db/migration`, dengan format nama
  **`Vx_DDMMYYYY_HHMM__deskripsi.sql`**, mis. `V1_15122026_0930__create_journal_tables.sql`.
  Flyway membacanya sebagai versi `1.15122026.0930`.
- Hibernate hanya **memvalidasi** skema (`ddl-auto: validate`), tidak pernah mengubahnya.
- Migrasi yang sudah di-commit/di-deploy **jangan diubah**: buat file migrasi baru.
- Beberapa replika start bersamaan aman: Flyway memakai lock di database, jadi hanya satu Pod yang
  menjalankan migrasi (lihat [docs/evidence/01-deploy.txt](docs/evidence/01-deploy.txt)).
- Readiness probe ikut mengecek DB: PostgreSQL tidak terjangkau berarti Pod `0/1` dan tidak menerima traffic.

## Jalankan lokal (tanpa Kubernetes)

```bash
./mvnw test                      # butuh Docker: PostgreSQL asli via Testcontainers
docker compose up -d             # PostgreSQL lokal (journal_db / journal / secret)
./mvnw spring-boot:run
curl localhost:8082/api/v1/info

# Port 5432 sudah dipakai PostgreSQL lain di laptop:
DB_HOST_PORT=25432 docker compose up -d
DB_URL=jdbc:postgresql://localhost:25432/journal_db ./mvnw spring-boot:run
```

## Pakai image dari Docker Hub

Setiap push ke `main` yang lolos CI mem-push image ke
[hendisantika/belajar-sesi13](https://hub.docker.com/r/hendisantika/belajar-sesi13/tags):
tag `<nomor run CI>` (mis. `14`, tidak berubah) dan `latest` (selalu yang terbaru). Isinya jar yang sama
dengan yang lolos uji deploy di kind. `GET /api/v1/info` menampilkan nomor tag itu di field `version`.

```bash
docker pull hendisantika/belajar-sesi13:latest      # atau tag tetap, mis. :14

# Aplikasi butuh PostgreSQL: pakai compose.yaml, lalu jalankan image di network yang sama
DB_HOST_PORT=25432 docker compose up -d --wait
docker run -d --rm --name journal-hub --network belajar-sesi13_default \
  -p 127.0.0.1:8082:8082 \
  -e DB_URL=jdbc:postgresql://postgres:5432/journal_db \
  hendisantika/belajar-sesi13:latest

curl localhost:8082/actuator/health/readiness       # {"status":"UP"} (termasuk db)
curl localhost:8082/api/v1/info                     # "version":"14" (nomor tag image)
curl localhost:8082/api/v1/journals                 # 2 jurnal seed dari Flyway

docker stop journal-hub && DB_HOST_PORT=25432 docker compose down   # data tetap di volume pgdata
```

Catatan:

- Image **multi-arch**: `linux/amd64` dan `linux/arm64` dalam satu tag (manifest list). `docker pull` otomatis
  mengambil arsitektur laptop/node, jadi di Mac Apple Silicon jalan native tanpa emulasi. Cek isinya:
  `docker buildx imagetools inspect hendisantika/belajar-sesi13:latest`. Tag lama `11` dan `12` hanya amd64.
- `DB_USER`/`DB_PASS` default-nya `journal`/`secret`, sama dengan `compose.yaml`. Isi `APP_API_KEY` bila
  ingin `secretConfigured: true`.
- Di minikube, manifest tetap memakai image lokal `journal-service:<versi>`. Untuk mencoba image Docker Hub:
  `kubectl -n accounting set image deploy/journal-service app=hendisantika/belajar-sesi13:14` (pakai tag
  tetap, jangan `latest`). Kembali ke image lokal dengan `rollout undo`.

## Step by step: Kubernetes dengan minikube

**Prasyarat:** Docker Desktop berjalan dengan memori minimal ±6 GB (Settings -> Resources; minikube memakai
4 GB), plus `kubectl` dan `minikube`:

```bash
brew install kubectl minikube        # macOS; OS lain: https://minikube.sigs.k8s.io/docs/start/
```

**Dari nol (cluster baru):**

```bash
./scripts/01-minikube-up.sh          # minikube 4 CPU / 4 GB + addon ingress & metrics-server + namespace accounting
./scripts/02-build-image.sh 2.0      # build image journal-service:2.0 langsung di dalam minikube
./scripts/03-deploy.sh               # kubectl apply -f k8s/: PostgreSQL (StatefulSet + PVC) lalu journal-service
kubectl -n accounting get pods -w    # tunggu postgres-0 dan 2 Pod journal-service READY 1/1 (Ctrl+C)
```

**Melanjutkan cluster yang sudah ada** (setelah `minikube stop`): image, objek Kubernetes, dan data di PVC
tetap tersimpan, jadi tidak perlu build/deploy ulang:

```bash
minikube start
kubectl -n accounting get pods -w    # tunggu semua Pod READY 1/1
```

Build ulang (`02-build-image.sh <versi baru>`) dan deploy hanya bila ada perubahan kode/manifest.

Rangkuman per slide:

| Step | Perintah                                   | Slide |
|------|--------------------------------------------|-------|
| 1    | instal `kubectl` & `minikube`              | 12    |
| 2    | `./scripts/01-minikube-up.sh`              | 13    |
| 3    | `./scripts/02-build-image.sh 2.0` dan `./scripts/02-build-image.sh 2.1` | 14 |
| 4-8  | `./scripts/03-deploy.sh` (PostgreSQL + journal-service sekaligus) | 15-19 |
| 9    | akses lewat Ingress (lihat di bawah)       | 20    |
| 10   | `./scripts/04-rollout-demo.sh`             | 21    |
| +    | `./scripts/05-probe-demo.sh`               | 11-12 |
| +    | `./scripts/06-data-persistence-demo.sh`    | 15-16 |

Urutan start tidak dijamin Kubernetes (tidak ada `depends_on`), jadi Deployment journal-service punya
**initContainer `wait-for-postgres`** yang menunggu `pg_isready` sebelum aplikasi (dan Flyway) dijalankan.

`01-minikube-up.sh` memakai `--memory=4096` (bukan 8192 seperti di slide) agar muat di Docker Desktop 8 GB.
Ubah dengan `MINIKUBE_MEMORY=8192 ./scripts/01-minikube-up.sh`.

### Akses

```bash
# port-forward (paling sederhana)
kubectl -n accounting port-forward svc/journal-service 8082:80
curl localhost:8082/api/v1/info

# Ingress: macOS/Windows -> jalankan `minikube tunnel` di terminal terpisah
curl -H "Host: accounting.local" http://127.0.0.1/api/v1/info
# Linux
curl -H "Host: accounting.local" http://$(minikube ip)/api/v1/info
# tanpa tunnel (dari dalam node minikube)
minikube ssh -- curl -s -H "'Host: accounting.local'" http://localhost/api/v1/info
```

Panggil `/api/v1/info` beberapa kali: field `pod` berganti-ganti, tanda Service/Ingress membagi request ke 2 replika.
Jumlah jurnal tetap sama dari Pod mana pun karena semua replika berbagi PostgreSQL.

Cek log aplikasi dan kondisi objek:

```bash
kubectl -n accounting logs -f deploy/journal-service          # log salah satu Pod
kubectl -n accounting logs -l app=journal-service --prefix    # log semua replika
kubectl -n accounting get pods,svc,pvc,hpa,ingress
```

Masuk ke database:

```bash
kubectl -n accounting exec -it postgres-0 -- psql -U journal -d journal_db -c '\dt'
kubectl -n accounting exec postgres-0 -- psql -U journal -d journal_db -c 'SELECT * FROM flyway_schema_history'
```

## Rolling update & rollback

```bash
kubectl -n accounting set image deploy/journal-service app=journal-service:2.1
kubectl -n accounting rollout status deploy/journal-service
kubectl -n accounting rollout history deploy/journal-service
kubectl -n accounting rollout undo deploy/journal-service      # kembali ke 2.0
```

Cara kerja rollback:

1. Setiap perubahan `spec.template` (mis. image) membuat **ReplicaSet baru** = satu revisi.
2. `maxSurge: 1, maxUnavailable: 0`: Pod baru dibuat dulu, Pod lama baru dimatikan setelah Pod baru **Ready**
   (readinessProbe). Kapasitas tidak pernah turun di bawah 2 replika.
3. `rollout undo` hanya mengaktifkan lagi ReplicaSet revisi sebelumnya (`revisionHistoryLimit: 5`),
   dengan proses bertahap yang sama. Tidak ada build ulang.
4. Bila Pod versi baru tidak pernah Ready, rollout berhenti dan Pod lama tetap melayani.
   Tinggal jalankan `rollout undo`.

**Data jurnal aman:** data tinggal di PostgreSQL dengan PVC `data-postgres-0`, bukan di Pod aplikasi. Jurnal yang
diposting sebelum update tetap ada setelah self-healing, rolling update 2.0 -> 2.1, rollback ke 2.0, dan
bahkan setelah Pod `postgres-0` dihapus. Buktinya ada di
[03-rollout-rollback.txt](docs/evidence/03-rollout-rollback.txt) dan
[06-data-persistence.txt](docs/evidence/06-data-persistence.txt).

**Rollback & migrasi Flyway.** `rollout undo` hanya mengganti image; **migrasi yang sudah jalan tidak
di-undo**. Karena itu setiap migrasi harus *backward-compatible* agar image lama tetap jalan di atas skema baru:

| Boleh langsung (expand)                         | Harus bertahap (contract di rilis berikutnya)            |
|-------------------------------------------------|----------------------------------------------------------|
| tambah tabel / kolom **nullable** / index       | hapus atau rename kolom/tabel                            |
| tambah kolom dengan DEFAULT                     | ubah tipe kolom, tambah NOT NULL pada kolom yang ada     |

Contoh rename `description` -> `memo`: (1) rilis N tambah kolom `memo` dan tulis ke dua kolom,
(2) rilis N+1 baca dari `memo`, (3) rilis N+2 baru hapus `description`. Setiap langkah aman di-rollback.
Versi lama juga mengabaikan migrasi "masa depan" di `flyway_schema_history`
(`spring.flyway.ignore-migration-patterns: "*:future"`), jadi tidak gagal start setelah rollback.

## Troubleshooting

| Gejala                 | Cek                                         | Penyebab umum / perbaikan                                     |
|------------------------|---------------------------------------------|---------------------------------------------------------------|
| `ImagePullBackOff`     | `kubectl describe pod`                      | image belum ada di minikube: `./scripts/02-build-image.sh`    |
| `CrashLoopBackOff`     | `kubectl logs --previous`                   | konfigurasi salah di ConfigMap/Secret                         |
| `Pending`              | `kubectl describe pod`                      | resource node kurang: turunkan `requests`                     |
| `OOMKilled`            | `describe` -> Last State                    | naikkan `limits.memory` / atur `MaxRAMPercentage`             |
| Running tapi `0/1`     | `describe` -> Readiness probe               | probe gagal / start lambat                                    |
| 503 dari Ingress       | `kubectl get endpointslices`                | tidak ada Pod Ready, atau selector label/port tidak cocok     |
| HPA `cpu: <unknown>`   | `kubectl top pods`                          | metrics-server belum siap (tunggu ±1 menit) / `requests.cpu` kosong |
| `Init:0/1` lama        | `kubectl logs <pod> -c wait-for-postgres`   | PostgreSQL belum Ready: cek `kubectl get pods,pvc`            |
| PVC `Pending`          | `kubectl describe pvc`                      | StorageClass tidak ada: `minikube addons enable storage-provisioner` |
| `CrashLoopBackOff` + log Flyway | `kubectl logs --previous`          | migrasi gagal / checksum berubah (file migrasi lama diedit): kembalikan file, buat migrasi baru |
| `password authentication failed` | `kubectl get secret postgres-secret -o yaml` | password di Secret diubah setelah volume dibuat: PostgreSQL hanya memakai `POSTGRES_PASSWORD` saat inisialisasi pertama |

## kubectl cheat sheet

Versi lengkap (kubectl + minikube, 2 halaman A4) untuk dicetak:
[docs/k8s-minikube-cheatsheet.pdf](docs/k8s-minikube-cheatsheet.pdf). Sumbernya
`docs/cheatsheet/k8s-minikube-cheatsheet.html`; render ulang PDF dengan `./scripts/build-cheatsheet.sh`.

```bash
kubectl get statefulset,deploy,rs,pods,svc,pvc,hpa,ingress -n accounting
kubectl describe pod -l app=journal-service
kubectl logs -f deploy/journal-service
kubectl get events -w
kubectl exec -it deploy/journal-service -- sh
kubectl scale deploy/journal-service --replicas=4        # sementara; HPA langsung mengembalikan ke minReplicas
kubectl top pods
kubectl config set-context --current --namespace=accounting
```

## Bersih-bersih

```bash
kubectl delete -f k8s/
# PVC dari volumeClaimTemplates TIDAK ikut terhapus (sengaja, agar data aman). Hapus data jurnal:
kubectl -n accounting delete pvc data-postgres-0
minikube stop        # atau: minikube delete
```
