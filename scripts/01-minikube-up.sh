#!/usr/bin/env bash
# Step 2: start cluster lokal + addon (ingress, metrics-server) + namespace accounting
# Memori Docker Desktop kecil? turunkan: MINIKUBE_MEMORY=3072 ./scripts/01-minikube-up.sh
set -euo pipefail
minikube start --driver=docker --cpus="${MINIKUBE_CPUS:-4}" --memory="${MINIKUBE_MEMORY:-4096}"
minikube addons enable ingress          # NGINX Ingress Controller
minikube addons enable metrics-server   # dibutuhkan HPA & kubectl top
kubectl get nodes
kubectl apply -f k8s/00-namespace.yaml
kubectl config set-context --current --namespace=accounting
