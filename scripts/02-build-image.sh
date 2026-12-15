#!/usr/bin/env bash
# Step 3: build image langsung ke Docker milik minikube (tanpa registry)
#   ./scripts/02-build-image.sh        -> journal-service:2.0
#   ./scripts/02-build-image.sh 2.1    -> journal-service:2.1 (untuk rolling update)
set -euo pipefail
VERSION="${1:-2.0}"
minikube image build -t "journal-service:${VERSION}" --build-opt="build-arg=VERSION=${VERSION}" .
# Image PostgreSQL: salin dari Docker laptop bila ada (lebih cepat), selain itu minikube menariknya sendiri
docker image inspect postgres:19-alpine3.24 >/dev/null 2>&1 && minikube image load postgres:19-alpine3.24 || true
minikube image ls | grep -E 'journal-service|postgres'

