#!/usr/bin/env bash
# Step 10: self-healing, scaling, rolling update 1.0 -> 1.1, lalu rollback ke 1.0.
# Prasyarat: ./scripts/02-build-image.sh 1.1 sudah dijalankan.
# Versi yang melayani dicek lewat port-forward ke Service (GET /api/v1/info).
set -euo pipefail
NS=accounting
k() { kubectl -n "$NS" "$@"; }

kubectl -n "$NS" port-forward svc/journal-service 8082:80 >/dev/null 2>&1 &
PF=$!
trap 'kill $PF 2>/dev/null || true' EXIT
sleep 3
version() { curl -s localhost:8082/api/v1/info | sed -E 's/.*"version":"([^"]*)".*"pod":"([^"]*)".*/version=\1 pod=\2/'; echo; }

echo "== Versi awal";                 version
echo "== Self-healing: hapus satu Pod"
k delete "$(k get pod -l app=journal-service -o name | head -1)" --wait=false
sleep 2; k get pods -l app=journal-service
k rollout status deploy/journal-service --timeout=120s

echo "== Rolling update ke 1.1"
k set image deploy/journal-service app=journal-service:1.1
k annotate deploy/journal-service kubernetes.io/change-cause="journal-service:1.1 - rolling update" --overwrite
k rollout status deploy/journal-service --timeout=180s
k rollout history deploy/journal-service
kill $PF 2>/dev/null || true
kubectl -n "$NS" port-forward svc/journal-service 8082:80 >/dev/null 2>&1 & PF=$!
sleep 3; echo "== Setelah update";   version

echo "== Rollback ke revisi sebelumnya"
k rollout undo deploy/journal-service
k rollout status deploy/journal-service --timeout=180s
k rollout history deploy/journal-service
kill $PF 2>/dev/null || true
kubectl -n "$NS" port-forward svc/journal-service 8082:80 >/dev/null 2>&1 & PF=$!
sleep 3; echo "== Setelah rollback"; version
