#!/usr/bin/env bash
# Step 8: apply semua manifest (deklaratif) lalu tunggu rollout selesai
set -euo pipefail
kubectl apply -f k8s/
kubectl -n accounting rollout status deployment/journal-service --timeout=180s
kubectl -n accounting get deploy,rs,pods,svc,hpa,ingress -o wide
kubectl -n accounting get endpointslices -l kubernetes.io/service-name=journal-service
