#!/usr/bin/env bash
# Renderiza un servicio tal y como lo hará Argo CD, para revisar el resultado.
# Uso: ./scripts/render.sh <entorno> <app>      p. ej. ./scripts/render.sh dev demo-app
set -euo pipefail
cd "$(dirname "$0")/.."
ENV=$1; APP=$2
DIR=envs/$ENV/$APP
GP=$(yq '.goldenPath' "$DIR/app.yaml")
helm template "$APP" "charts/golden-paths/$GP" -f "$DIR/values.yaml" --set environment="$ENV" --namespace "$(yq '.team' "$DIR/app.yaml")-$ENV"
