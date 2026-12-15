#!/usr/bin/env bash
# Step 10: self-healing, rolling update 2.0 -> 2.1, lalu rollback ke 2.0.
# Data jurnal tinggal di PostgreSQL (PVC), jadi jurnal yang diposting sebelum update tetap ada
# setelah Pod aplikasi diganti, di-update, maupun di-rollback.
# Prasyarat: ./scripts/02-build-image.sh 2.1 sudah dijalankan.
set -euo pipefail
NS=accounting
k() { kubectl -n "$NS" "$@"; }
PF=""
forward() {
  [ -n "$PF" ] && kill "$PF" 2>/dev/null || true
  kubectl -n "$NS" port-forward svc/journal-service 8082:80 >/dev/null 2>&1 & PF=$!
  sleep 3
}
trap '[ -n "$PF" ] && kill "$PF" 2>/dev/null || true' EXIT
version() { curl -s localhost:8082/api/v1/info | sed -E 's/.*"version":"([^"]*)".*"pod":"([^"]*)".*/version=\1 pod=\2/'; echo; }
# Ada nomor jurnal ini di database? + jumlah jurnal
check() {
  curl -s localhost:8082/api/v1/journals | grep -q "\"$NUMBER\"" && echo "jurnal $NUMBER ADA" || echo "jurnal $NUMBER HILANG"
  echo "jumlah jurnal: $(curl -s localhost:8082/api/v1/journals | grep -o '"number"' | wc -l | tr -d ' ')"
}

forward
echo "== Versi awal"; version
echo "== Posting jurnal sebelum update"
NUMBER=$(curl -s -X POST localhost:8082/api/v1/journals -H 'Content-Type: application/json' -d '{
  "journalDate":"2026-12-15","description":"Pendapatan jasa (sebelum rolling update)",
  "lines":[{"accountCode":"1101","debit":2500000},{"accountCode":"4101","credit":2500000}]}' \
  | sed -E 's/.*"number":"([^"]*)".*/\1/')
check

echo; echo "== Self-healing: hapus satu Pod aplikasi"
k delete "$(k get pod -l app=journal-service -o name | head -1)" --wait=false
sleep 2; k get pods -l app=journal-service
k rollout status deploy/journal-service --timeout=120s
forward; check

echo; echo "== Rolling update ke 2.1"
k set image deploy/journal-service app=journal-service:2.1
k annotate deploy/journal-service kubernetes.io/change-cause="journal-service:2.1 - rolling update" --overwrite
k rollout status deploy/journal-service --timeout=180s
k rollout history deploy/journal-service
forward; echo "== Setelah update"; version; check

echo; echo "== Rollback ke revisi sebelumnya"
k rollout undo deploy/journal-service
k rollout status deploy/journal-service --timeout=180s
k rollout history deploy/journal-service
forward; echo "== Setelah rollback"; version; check
