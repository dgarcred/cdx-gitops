#!/usr/bin/env bash
# Hook PostToolUse: tras cada Edit/Write de Claude, valida SOLO lo que toca ese fichero.
# Entrada: JSON por stdin. Salida: 0 = correcto (silencio); 2 = Claude recibe el stderr y corrige.
set -uo pipefail
cd "$(dirname "$0")/../.." || exit 0

file=$(jq -r '.tool_input.file_path // ""')
rel=${file#"$PWD"/}
[ -f "$rel" ] || exit 0

fallo() { printf 'Validación de %s:\n%s\n' "$rel" "$1" >&2; exit 2; }

# 1. Sintaxis YAML (las plantillas de Helm no son YAML válido hasta renderizarlas)
case "$rel" in
  charts/*/templates/*) ;;
  *.yaml|*.yml) out=$(yq 'true' "$rel" 2>&1 >/dev/null) || fallo "$out" ;;
esac

# 2. Render o lint de lo afectado
case "$rel" in
  envs/*/*/*.yaml)
    IFS=/ read -r _ env app _ <<<"$rel"
    # En un alta los dos ficheros se crean por separado: espera a tener ambos
    [ -f "envs/$env/$app/app.yaml" ] && [ -f "envs/$env/$app/values.yaml" ] || exit 0
    out=$(./scripts/render.sh "$env" "$app" 2>&1 >/dev/null) || fallo "$out"
    ;;
  charts/golden-paths/*)
    IFS=/ read -r _ _ gp _ <<<"$rel"
    chart=charts/golden-paths/$gp
    out=$(helm lint --quiet "$chart" -f "$chart/ci/test-values.yaml" 2>&1) || fallo "$out"
    ;;
esac
exit 0
