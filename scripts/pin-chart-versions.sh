#!/usr/bin/env bash
# Fija en cada platform/apps/*.yaml la ÚLTIMA versión publicada de su chart.
# Principio: versiones siempre fijadas en Git (reproducible). Para actualizarlas
# después, vuelve a ejecutarlo y revisa el diff (en un equipo real: Renovate).
set -euo pipefail
cd "$(dirname "$0")/.."
declare -A REPOS=(
  [argo]=https://argoproj.github.io/argo-helm
  [istio]=https://blob.istio.io/istio-release/charts
  [kyverno]=https://kyverno.github.io/kyverno/
  [hashicorp]=https://helm.releases.hashicorp.com
  [external-secrets]=https://charts.external-secrets.io
  [jenkins]=https://charts.jenkins.io
  [falcosecurity]=https://falcosecurity.github.io/charts
)
for name in "${!REPOS[@]}"; do helm repo add "$name" "${REPOS[$name]}" --force-update >/dev/null; done
helm repo update >/dev/null

# Topes de versión: Kyverno 1.20 (chart 3.10) rechaza las ClusterPolicy que usa este repo.
declare -A MAX=( [kyverno/kyverno]="<3.10.0" )

for f in platform/apps/*.yaml platform/apps-optional/*.yaml; do
  [ -f "$f" ] || continue
  chart=$(yq '.spec.sources[0].chart // ""' "$f")
  [ -z "$chart" ] && continue
  url=$(yq '.spec.sources[0].repoURL' "$f")
  repo=""
  for name in "${!REPOS[@]}"; do [ "${REPOS[$name]}" == "$url" ] && repo=$name; done
  version=$(helm search repo "$repo/$chart" --version "${MAX[$repo/$chart]:->0.0.0}" -o json | jq -r --arg c "$repo/$chart" '.[] | select(.name==$c) | .version' | head -1)
  current=$(yq '.spec.sources[0].targetRevision' "$f")
  if [ "${1:-}" == "--only-unpinned" ] && [[ "$current" != *PIN-ME* ]]; then continue; fi
  yq -i ".spec.sources[0].targetRevision = \"$version\"" "$f"
  printf "%-32s %-18s %s → %s\n" "$f" "$repo/$chart" "$current" "$version"
done
echo "✔ Revisa el diff (git diff platform/apps) y haz commit."
echo "  Importante: istio-base, istiod, istio-cni y ztunnel deben tener la MISMA versión."
