#!/usr/bin/env bash
# Data jurnal bertahan saat Pod PostgreSQL di-restart: data ada di PVC data-postgres-0, bukan di Pod.
set -euo pipefail
NS=accounting
k() { kubectl -n "$NS" "$@"; }
sql() { k exec postgres-0 -- psql -U journal -d journal_db -tAc "$1"; }

echo "== PVC";                          k get pvc
echo "== Jumlah jurnal sebelum restart: $(sql 'SELECT count(*) FROM journal_entry')"
echo "== Riwayat Flyway";               sql 'SELECT version, description, success FROM flyway_schema_history ORDER BY installed_rank'
echo "== Hapus Pod postgres-0 (StatefulSet membuat ulang dengan nama & PVC yang sama)"
k delete pod postgres-0
k rollout status statefulset/postgres --timeout=180s
k wait --for=condition=Ready pod/postgres-0 --timeout=120s
echo "== Jumlah jurnal setelah restart: $(sql 'SELECT count(*) FROM journal_entry')"
sql "SELECT number, description, posted_by FROM journal_entry ORDER BY id"
echo "== journal-service tetap melayani (readiness termasuk cek db)"
sleep 5
k get pods -l app=journal-service
