# belajar-sesi13

**Sesi 13 - Kubernetes, Messaging & Hybrid-Cloud Deployment** (Spring Boot Training, Modul 03)

Versi belajar yang sengaja disederhanakan: **satu service (`journal-service`) tanpa database**. Data jurnal disimpan
in-memory, jadi kita bisa fokus ke Kubernetes: Deployment, Service, ConfigMap, Secret, probes, resource
requests/limits, HPA, Ingress, rolling update, dan rollback.

Messaging (Kafka) dan hybrid cloud dibahas sebagai **catatan desain**: lihat
[docs/design-note-messaging-hybrid-cloud.md](docs/design-note-messaging-hybrid-cloud.md).

## Isi repository

```
src/                      journal-service (Spring Boot 4.2, Java 25), port 8082
Dockerfile                multi-stage, JRE non-root, VERSION -> APP_VERSION
k8s/
  00-namespace.yaml       namespace accounting
  journal-config.yaml     ConfigMap journal-config + Secret journal-secret
  journal-deployment.yaml Deployment 2 replika, probes, requests/limits, RollingUpdate
  journal-service.yaml    Service ClusterIP :80 -> :8082
  journal-hpa.yaml        HPA 2-6 replika, CPU 70%
  ingress.yaml            accounting.local/api/v1 -> journal-service
scripts/                  01..05: minikube, build image, deploy, rollout/rollback, probe demo
docs/evidence/            output asli dari minikube (endpoint deployment evidence)
```

## Endpoint

| Method | Path                              | Keterangan                                                          |
|--------|-----------------------------------|---------------------------------------------------------------------|
| GET    | `/api/v1/info`                    | versi, environment (ConfigMap), nama Pod, Secret terpasang (masked) |
| GET    | `/api/v1/journals`                | daftar jurnal (2 data contoh dimuat saat start)                     |
| GET    | `/api/v1/journals/{id}`           | detail jurnal                                                       |
| POST   | `/api/v1/journals`                | posting jurnal; tidak seimbang -> 422                               |
| POST   | `/api/v1/chaos/readiness/refuse`  | lab: readiness DOWN (Pod keluar dari Service)                       |
| POST   | `/api/v1/chaos/readiness/accept`  | lab: readiness UP lagi                                              |
| POST   | `/api/v1/chaos/liveness/broken`   | lab: liveness DOWN (container di-restart kubelet)                   |
| GET    | `/actuator/health/{liveness,readiness}` | probe Kubernetes                                              |

Endpoint chaos hanya aktif bila `APP_CHAOS_ENABLED=true`.

```bash
curl -X POST localhost:8082/api/v1/journals -H 'Content-Type: application/json' -d '{
  "journalDate":"2026-12-15","description":"Pendapatan jasa",
  "lines":[{"accountCode":"1101","debit":2500000},{"accountCode":"4101","credit":2500000}]}'
```

## Jalankan lokal (tanpa Kubernetes)

```bash
./mvnw test
./mvnw spring-boot:run
curl localhost:8082/api/v1/info
```

## Step by step: Kubernetes dengan minikube

| Step | Perintah                                   | Slide |
|------|--------------------------------------------|-------|
| 1    | instal `kubectl` & `minikube`              | 12    |
| 2    | `./scripts/01-minikube-up.sh`              | 13    |
| 3    | `./scripts/02-build-image.sh 1.0` dan `./scripts/02-build-image.sh 1.1` | 14 |
| 6-8  | `./scripts/03-deploy.sh`                   | 17-19 |
| 9    | akses lewat Ingress (lihat di bawah)       | 20    |
| 10   | `./scripts/04-rollout-demo.sh`             | 21    |
| +    | `./scripts/05-probe-demo.sh`               | 11-12 |

Step 4-5 (PostgreSQL StatefulSet + PVC) **sengaja dilewati** di versi ini karena belum memakai database.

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

## Rolling update & rollback

```bash
kubectl -n accounting set image deploy/journal-service app=journal-service:1.1
kubectl -n accounting rollout status deploy/journal-service
kubectl -n accounting rollout history deploy/journal-service
kubectl -n accounting rollout undo deploy/journal-service      # kembali ke 1.0
```

Cara kerja rollback:

1. Setiap perubahan `spec.template` (mis. image) membuat **ReplicaSet baru** = satu revisi.
2. `maxSurge: 1, maxUnavailable: 0`: Pod baru dibuat dulu, Pod lama baru dimatikan setelah Pod baru **Ready**
   (readinessProbe). Kapasitas tidak pernah turun di bawah 2 replika.
3. `rollout undo` hanya mengaktifkan lagi ReplicaSet revisi sebelumnya (`revisionHistoryLimit: 5`),
   dengan proses bertahap yang sama. Tidak ada build ulang.
4. Bila Pod versi baru tidak pernah Ready, rollout berhenti dan Pod lama tetap melayani.
   Tinggal jalankan `rollout undo`.

**Data jurnal:** di versi ini data in-memory, jadi jurnal hasil POST **hilang** saat Pod diganti (update,
rollback, restart), dan tiap replika punya datanya sendiri. Keterbatasan ini sengaja diperlihatkan: agar
rolling update/rollback "tanpa mengubah data jurnal", data harus tinggal di luar Pod (PostgreSQL + PVC), dan
migrasi skema harus backward-compatible (expand dulu, contract belakangan) supaya image lama tetap jalan
setelah rollback. Itu langkah berikutnya.

Bukti hasil jalan di minikube: [docs/evidence/03-rollout-rollback.txt](docs/evidence/03-rollout-rollback.txt).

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

## kubectl cheat sheet

```bash
kubectl get deploy,rs,pods,svc,hpa,ingress -n accounting
kubectl describe pod -l app=journal-service
kubectl logs -f deploy/journal-service
kubectl get events -w
kubectl exec -it deploy/journal-service -- sh
kubectl scale deploy/journal-service --replicas=4        # sementara; HPA tetap memegang kendali
kubectl top pods
kubectl config set-context --current --namespace=accounting
```

## Bersih-bersih

```bash
kubectl delete -f k8s/
minikube stop        # atau: minikube delete
```
