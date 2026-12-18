#!/usr/bin/env bash
# Aplica la raíz. Desde aquí Argo CD crea todo lo demás, ola a ola.
# La plataforma se quedará esperando en la ola de Vault hasta que ejecutes 03-vault-init.sh:
# es intencionado (Vault arranca "sellado" y no está Ready hasta desprecintarlo).
set -euo pipefail
cd "$(dirname "$0")/.."
kubectl apply -f bootstrap/root.yaml
echo "✔ Raíz aplicada. Sigue el progreso con: argocd app list   (o en la interfaz web)"
