#!/usr/bin/env bash
# Instala Argo CD UNA vez con Helm, usando la MISMA versión y los MISMOS values
# que después usará Argo CD para gestionarse a sí mismo (platform/apps/10-argocd.yaml).
# Así, cuando Argo CD "adopta" su propia instalación, no hay diferencias.
set -euo pipefail
cd "$(dirname "$0")/.."

VERSION=$(yq '.spec.sources[0].targetRevision' platform/apps/10-argocd.yaml)
if [[ "$VERSION" == *PIN-ME* ]]; then
  echo "✘ Primero fija las versiones: ./scripts/pin-chart-versions.sh"; exit 1
fi

helm repo add argo https://argoproj.github.io/argo-helm >/dev/null
helm repo update argo >/dev/null
helm upgrade --install argocd argo/argo-cd \
  --namespace argocd --create-namespace \
  --version "$VERSION" \
  -f platform/values/argocd.yaml \
  --wait

echo "✔ Argo CD $VERSION instalado"
echo "Contraseña de admin:"
kubectl -n argocd get secret argocd-initial-admin-secret -o jsonpath="{.data.password}" | base64 -d; echo
