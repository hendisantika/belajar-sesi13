# Catatan Desain: Messaging Async & Opsi Hybrid Cloud

Deliverable Sesi 13: *hybrid-cloud/messaging design note*.

## 0. Batas demo (apa yang dijalankan vs yang hanya didesain)

| Topik                          | Status di repo ini                                              |
|--------------------------------|-----------------------------------------------------------------|
| Deployment, Service, ConfigMap, Secret, probes, requests/limits | **Dijalankan** di minikube (`k8s/`, `docs/evidence/`) |
| HPA, Ingress, rolling update, rollback | **Dijalankan** di minikube                                 |
| Database (PostgreSQL StatefulSet + PVC, Flyway) | **Dijalankan**: data jurnal bertahan saat rollout, rollback & restart |
| Kafka / RabbitMQ, report-service    | **Desain saja** (bagian 1)                                 |
| Hybrid cloud (VPN, replica, DR)     | **Desain saja** (bagian 2)                                 |
| Gateway + rate limit (Redis)        | **Desain saja**: Ingress NGINX langsung ke journal-service |

## 1. Messaging: event `journal.posted` untuk reporting async

### Alur

```mermaid
sequenceDiagram
    participant C as Client
    participant J as journal-service
    participant DB as PostgreSQL (journal_db)
    participant R as Outbox relay
    participant K as Kafka topic journal.posted
    participant RS as report-service (group report-service)
    participant RDB as report_db

    C->>J: POST /api/v1/journals
    J->>DB: BEGIN: insert jurnal + insert outbox_event, lalu COMMIT
    J-->>C: 201 Created (tidak menunggu laporan)
    R->>DB: SELECT ... FOR UPDATE SKIP LOCKED (outbox belum terkirim)
    R->>K: send(key = journalId, value = event JSON)
    R->>DB: tandai published_at
    K-->>RS: poll (partisi dibagi antar replika)
    RS->>RDB: BEGIN: insert processed_event(event_id) ON CONFLICT DO NOTHING
    alt event baru
        RS->>RDB: update saldo akun, lalu COMMIT
    else duplikat
        RS->>RDB: lewati (saldo tidak berubah)
    end
    RS->>K: commit offset
```

### Keputusan desain

| Keputusan | Alasan |
|-----------|--------|
| **Kafka** untuk `journal.posted` | satu event dipakai banyak konsumen (laporan, audit, notifikasi), bisa *replay* dari retensi. RabbitMQ lebih cocok untuk *task queue* seperti generate PDF / kirim email. |
| **Transactional outbox** | jurnal & event ditulis di satu transaksi DB. Broker down tidak menghilangkan event (tertahan di `outbox_event`, dikirim ulang). Menghindari *dual write* jurnal ke DB dan Kafka secara terpisah. |
| **Key = journalId** | event satu jurnal selalu ke partisi yang sama, jadi urutannya terjaga per jurnal. |
| **Consumer group `report-service`** | 3 partisi bisa dibagi ke maksimal 3 Pod report-service. Pod ke-4 akan menganggur. |
| **At-least-once + idempotent consumer** | event bisa datang 2x (relay crash setelah kirim sebelum tandai, atau consumer crash sebelum commit offset). Dedup memakai tabel `processed_event(event_id PK)` di **transaksi yang sama** dengan update saldo. |
| **Retry lalu dead letter topic** | error sementara: retry 3x (jeda 1 detik). Tetap gagal: `journal.posted.DLT`. Pesan rusak / `schemaVersion` tak dikenal langsung masuk DLT tanpa retry. DLT dipantau dan diproses ulang manual. |
| **Skema event berversi** | `schemaVersion: 1`. Penambahan field = kompatibel (konsumen mengabaikan field asing). Perubahan yang merusak = versi baru / topic baru. |
| **Eventual consistency** | laporan tertinggal < 1 detik dari jurnal. Endpoint laporan harus menyebutkan hal ini. Saldo real-time untuk keputusan transaksi tetap dibaca dari journal-service. |

### Contoh payload

```json
{
  "eventId": "0b8f6a8e-3c1d-4d5e-9f62-6a1f0c7d2b11",
  "eventType": "journal.posted",
  "schemaVersion": 1,
  "occurredAt": "2026-12-15T02:10:30Z",
  "companyId": 1,
  "journalId": 42,
  "number": "JV-20261215-0042",
  "journalDate": "2026-12-15",
  "lines": [
    { "accountCode": "1101", "debit": 2500000, "credit": 0 },
    { "accountCode": "4101", "debit": 0, "credit": 2500000 }
  ]
}
```

### Di Kubernetes (rencana)

- Kafka: StatefulSet (KRaft, tanpa ZooKeeper) + PVC, atau managed (Amazon MSK / Confluent Cloud) di produksi.
- `KAFKA_BOOTSTRAP_SERVERS=kafka:9092` lewat ConfigMap. Kredensial SASL lewat Secret.
- report-service: Deployment terpisah, di-scale independen, maksimal sebanyak jumlah partisi.
- Readiness journal-service **tidak** bergantung pada Kafka: Kafka down tidak menghentikan posting jurnal
  (event tertahan di outbox).

## 2. Opsi hybrid cloud

### Diagram

```mermaid
flowchart LR
    subgraph ONPREM["DATA CENTER LOKAL (on-premise)"]
        LB1["Nginx / Ingress"]
        APP1["journal-service x2<br/>(stateless)"]
        PG1[("PostgreSQL<br/>PRIMARY")]
        V1["Vault / Secret store"]
        LB1 --> APP1 --> PG1
        V1 -.-> APP1
    end

    subgraph CLOUD["CLOUD (mis. AWS)"]
        LB2["Load Balancer / Ingress"]
        APP2["journal-service x N<br/>(HPA)"]
        RS["report-service"]
        PG2[("Read replica<br/>laporan & DR")]
        S3[("Object storage<br/>backup terenkripsi")]
        KAF["Kafka (MSK)"]
        SM["Secrets Manager"]
        LB2 --> APP2
        RS --> PG2
        KAF --> RS
        SM -.-> APP2
    end

    USERS(("Pengguna")) --> GW["DNS / GSLB"]
    GW --> LB1
    GW --> LB2
    APP2 -- "tulis lewat VPN" --> PG1
    PG1 == "streaming replication" ==> PG2
    PG1 == "backup terenkripsi" ==> S3
    APP1 -- "outbox -> event" --> KAF
    ONPREM <-. "site-to-site VPN / dedicated link" .-> CLOUD
```

### Opsi per lapisan

| Lapisan | Opsi A: on-prem utama, cloud untuk burst & DR (**direkomendasikan**) | Opsi B: cloud utama, on-prem untuk data teregulasi |
|---------|---------------------------------------------------------------------------|----------------------------------------------------|
| **API** | Ingress di kedua sisi. DNS/GSLB membagi traffic. Cloud menambah Pod via HPA saat beban puncak (tutup buku). Image & manifest identik, beda hanya ConfigMap. | Semua API di cloud. Endpoint yang menyentuh data teregulasi diproksikan ke on-prem. |
| **Database** | Primary on-prem. Read replica di cloud untuk laporan & DR. Tulis dari cloud lewat VPN (latensi + ±10-40 ms, jadi batasi query *chatty*). | Primary di cloud (RDS). Hanya tabel teregulasi yang tinggal on-prem. Lebih rumit karena ada dua sumber kebenaran. |
| **Network** | Site-to-site VPN (IPsec) untuk mulai. Dedicated link (Direct Connect) bila volume/latensi menuntut. Hanya port DB & Kafka yang dibuka antar-site. Semuanya TLS. | Sama, plus private endpoint untuk layanan managed. |
| **Secrets** | Satu sumber kebenaran (Vault on-prem atau Secrets Manager), disinkronkan ke cluster lewat External Secrets Operator. Tidak ada secret di Git atau di image. | Secrets Manager + External Secrets. Vault on-prem hanya untuk kunci data teregulasi. |
| **CI/CD** | Satu pipeline, image sama di satu registry. Deploy ke dua cluster (GitOps, mis. Argo CD) dengan overlay per lokasi (`k8s/overlays/onprem`, `k8s/overlays/cloud`). | Sama. |

### Prinsip yang membuat hybrid mudah

1. **Aplikasi stateless**: tanpa session lokal (JWT), tanpa file lokal. Pod bisa jalan di sisi mana pun.
   Di repo ini journal-service sudah stateless: data jurnal di PostgreSQL, Pod aplikasi bisa diganti kapan saja.
2. **Konfigurasi per lokasi** lewat ConfigMap/Secret (`APP_ENVIRONMENT`, `DB_URL`, ...), bukan rebuild image.
3. **Klasifikasi data** menentukan apa yang boleh ke cloud (mis. data jurnal mentah tetap on-prem, laporan
   agregat boleh di cloud).
4. **Uji failover berkala**: promote replica cloud menjadi primary, lalu ukur RPO/RTO.
5. **Environment parity**: minikube (lab), on-prem, dan cloud memakai manifest yang sama. Perbedaannya
   hanya di overlay (replika, resource, host Ingress, StorageClass).
