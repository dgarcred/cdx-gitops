#!/usr/bin/env bash
# Renderiza todos los servicios del catálogo (envs/*/*/app.yaml) como lo haría Argo CD.
# Uso: ./scripts/render-all.sh [directorio-salida]
set -euo pipefail
cd "$(dirname "$0")/.."
OUT=${1:-rendered}
rm -rf "$OUT" && mkdir -p "$OUT"
for appfile in envs/*/*/app.yaml; do
  dir=$(dirname "$appfile"); env=$(echo "$dir" | cut -d/ -f2); app=$(yq '.app' "$appfile")
  gp=$(yq '.goldenPath' "$appfile")
  echo "→ $env/$app ($gp)"
  helm template "$app" "charts/golden-paths/$gp" -f "$dir/values.yaml" --set environment="$env" > "$OUT/$env-$app.yaml"
done
echo "✔ Renderizado en $OUT/"
