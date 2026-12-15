#!/usr/bin/env bash
# Demo probe (butuh APP_CHAOS_ENABLED=true di ConfigMap):
#   1. readiness REFUSING -> Pod 0/1 Ready, IP-nya keluar dari EndpointSlice Service (tidak dapat traffic)
#   2. liveness BROKEN    -> kubelet me-restart container (kolom RESTARTS bertambah)
set -euo pipefail
NS=accounting
POD=$(kubectl -n "$NS" get pod -l app=journal-service -o jsonpath='{.items[0].metadata.name}')
call() { kubectl -n "$NS" exec "$POD" -c app -- wget -qO- --post-data='' "http://127.0.0.1:8082/api/v1/chaos/$1"; echo; }

echo "== Pod target: $POD"
echo "== 1) readiness -> REFUSING_TRAFFIC";  call readiness/refuse
sleep 15
kubectl -n "$NS" get pods -l app=journal-service
# EndpointSlice: Pod yang tidak Ready tetap tercatat tetapi ready=false -> Service tidak mengirim traffic
kubectl -n "$NS" get endpointslices -l kubernetes.io/service-name=journal-service \
  -o jsonpath='{range .items[*].endpoints[*]}{.targetRef.name} {.addresses[0]} ready={.conditions.ready}{"\n"}{end}'
echo "== readiness -> ACCEPTING_TRAFFIC";     call readiness/accept
sleep 10
kubectl -n "$NS" get pods -l app=journal-service

echo "== 2) liveness -> BROKEN";              call liveness/broken
sleep 40
kubectl -n "$NS" get pods -l app=journal-service
kubectl -n "$NS" get events --field-selector involvedObject.name="$POD" | grep -Ei 'unhealthy|killing|restart|started' | tail -5
