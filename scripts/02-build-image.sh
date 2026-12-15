#!/usr/bin/env bash
# Step 3: build image langsung ke Docker milik minikube (tanpa registry)
#   ./scripts/02-build-image.sh        -> journal-service:1.0
#   ./scripts/02-build-image.sh 1.1    -> journal-service:1.1 (untuk rolling update)
set -euo pipefail
VERSION="${1:-1.0}"
minikube image build -t "journal-service:${VERSION}" --build-opt="build-arg=VERSION=${VERSION}" .
minikube image ls | grep journal-service
