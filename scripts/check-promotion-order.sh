#!/usr/bin/env bash
# Política de promoción como código (se ejecuta en la CI de cada PR):
#   1. Una versión solo puede llegar a PRE si antes estuvo en DEV.
#   2. Una versión solo puede llegar a PRO si antes estuvo en PRE.
# "Estuvo" = aparece en el historial de Git de envs/<entorno-anterior>/<app>/values.yaml.
# Así nadie puede saltarse un entorno editando directamente envs/pro.
#
# Uso: ./scripts/check-promotion-order.sh [rama-base]   (por defecto origin/main)
set -euo pipefail
cd "$(dirname "$0")/.."
BASE=${1:-origin/main}
git fetch -q origin main 2>/dev/null || true

declare -A PREV=( [pre]=dev [pro]=pre )
fail=0
changed=$(git diff --name-only "$BASE"...HEAD -- 'envs/pre/*/values.yaml' 'envs/pro/*/values.yaml' || true)
[ -z "$changed" ] && { echo "Sin cambios de versión en pre/pro"; exit 0; }

for f in $changed; do
  [ -f "$f" ] || continue                       # servicio eliminado
  env=$(echo "$f" | cut -d/ -f2); app=$(echo "$f" | cut -d/ -f3)
  prev=${PREV[$env]}
  tag=$(yq '.image.tag' "$f")
  prevfile="envs/$prev/$app/values.yaml"
  # Sin 'grep -q': cortaría la tubería al primer acierto y, con pipefail, git log fallaría (SIGPIPE)
  if git log -p --all -- "$prevfile" | grep -E "^[+ ].*tag: \"?${tag}\"?\$" >/dev/null; then
    echo "✔ $app $tag → $env (estuvo en $prev)"
  else
    echo "✘ $app $tag → $env: esa versión NUNCA estuvo en $prev. Promociona en orden: dev → pre → pro"
    fail=1
  fi
done
exit $fail
