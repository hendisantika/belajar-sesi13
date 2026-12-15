#!/usr/bin/env bash
# Render docs/cheatsheet/k8s-minikube-cheatsheet.html -> docs/k8s-minikube-cheatsheet.pdf
# (Chrome/Chromium headless). Ubah isi di file HTML, lalu jalankan ulang script ini.
set -euo pipefail
cd "$(dirname "$0")/.."
CHROME="${CHROME:-}"
for c in "$CHROME" "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome" google-chrome chromium chromium-browser; do
  if [ -n "$c" ] && command -v "$c" >/dev/null 2>&1 || [ -x "$c" ]; then CHROME="$c"; break; fi
done
[ -n "$CHROME" ] || { echo "Chrome/Chromium tidak ditemukan (set CHROME=/path/ke/chrome)"; exit 1; }
"$CHROME" --headless=new --disable-gpu --no-pdf-header-footer \
  --print-to-pdf="$PWD/docs/k8s-minikube-cheatsheet.pdf" \
  "file://$PWD/docs/cheatsheet/k8s-minikube-cheatsheet.html" 2>/dev/null
echo "OK: docs/k8s-minikube-cheatsheet.pdf"
