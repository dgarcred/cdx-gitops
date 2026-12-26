#!/usr/bin/env bash
# Versión local de .github/workflows/ci.yaml. Omite (y lo dice) lo que no esté instalado.
# Solo muestra la salida de lo que falla, para no gastar contexto de Claude.
set -uo pipefail
cd "$(dirname "$0")/../../../.." || exit 1
TMP=$(mktemp -d); trap 'rm -rf "$TMP"' EXIT
fallos=0

paso() {   # paso <nombre> <comando...>
  local nombre=$1; shift
  if "$@" >"$TMP/log" 2>&1; then echo "OK       $nombre"
  else echo "FALLO    $nombre"; tail -n 30 "$TMP/log" | sed 's/^/         /'; fallos=$((fallos + 1)); fi
}
omitido() { echo "OMITIDO  $1 (falta $2)"; }
hay() { command -v "$1" >/dev/null 2>&1; }

yaml_ok() {
  local f rc=0
  while IFS= read -r f; do
    [ -f "$f" ] || continue
    yq 'true' "$f" >/dev/null || { echo "↑ $f"; rc=1; }
  done < <(git ls-files -co --exclude-standard '*.yaml' '*.yml' | grep -v '/templates/')
  return $rc
}

# Los .tgz vendorizados deben coincidir con charts/libs. Chart.yaml se excluye: helm lo reformatea.
deps_ok() {
  local tgz lib d rc=0
  for tgz in charts/libs/*/charts/*.tgz charts/golden-paths/*/charts/*.tgz; do
    lib=$(basename "$tgz" | sed -E 's/-[0-9]+\..*//'); d=$(mktemp -d -p "$TMP")
    tar xzf "$tgz" -C "$d" || return 1
    diff -r -x charts -x Chart.yaml -x Chart.lock "$d/$lib" "charts/libs/$lib" \
      || { echo "↑ $tgz desactualizado"; rc=1; }
    [ "$(yq .version "$d/$lib/Chart.yaml")" = "$(yq .version "charts/libs/$lib/Chart.yaml")" ] \
      || { echo "↑ $tgz tiene otra versión"; rc=1; }
  done
  return $rc
}

lint_ok() {
  local c rc=0
  for c in charts/golden-paths/*/; do helm lint --quiet "$c" -f "${c}ci/test-values.yaml" || rc=1; done
  return $rc
}

tests_ok() {
  local c rc=0
  for c in charts/golden-paths/*/; do [ ! -d "${c}tests" ] || helm unittest "$c" || rc=1; done
  return $rc
}

kyverno_ok() {
  local f rc=0
  for f in "$TMP"/rendered/*.yaml; do
    kyverno apply platform/manifests/kyverno-policies/ --resource "$f" \
      --values-file ci/kyverno-values.yaml --audit-warn || rc=1
  done
  return $rc
}

paso "sintaxis YAML" yaml_ok
if hay yamllint; then paso yamllint yamllint -c .yamllint .; else omitido yamllint yamllint; fi
paso "dependencias" deps_ok
paso "helm lint" lint_ok
if helm plugin list | grep -q '^unittest'; then paso "helm unittest" tests_ok
else omitido "helm unittest" "plugin unittest"; fi
paso "render de todos los servicios" ./scripts/render-all.sh "$TMP/rendered"
if hay kubeconform; then
  paso kubeconform kubeconform -strict -summary -schema-location default \
    -schema-location 'https://raw.githubusercontent.com/datreeio/CRDs-catalog/main/{{.Group}}/{{.ResourceKind}}_{{.ResourceAPIVersion}}.json' \
    "$TMP/rendered/"
else omitido kubeconform kubeconform; fi
if hay kyverno; then paso kyverno kyverno_ok; else omitido kyverno kyverno; fi
if hay trivy; then paso trivy trivy config --severity HIGH,CRITICAL --exit-code 1 "$TMP/rendered/"
else omitido trivy trivy; fi
if hay gitleaks; then paso gitleaks gitleaks detect --no-banner --redact; else omitido gitleaks gitleaks; fi
paso "orden de promoción (solo commits)" ./scripts/check-promotion-order.sh

echo; [ "$fallos" -eq 0 ] && echo "Sin fallos" || echo "$fallos comprobaciones con fallos"
[ "$fallos" -eq 0 ]
