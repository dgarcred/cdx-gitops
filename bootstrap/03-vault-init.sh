#!/usr/bin/env bash
# Inicializa y desprecinta Vault. Es el "secret zero" del bootstrap: no se puede
# hacer con GitOps porque genera las claves maestras.
#
# LAB: 1 clave (key-shares=1). PRODUCCIÓN: Shamir 5/3 repartido entre personas,
# o mejor auto-unseal con un KMS (seal "awskms"/"gcpckms"/"transit").
#
# Si el pod de Vault se reinicia (p. ej. reinicias Docker), vuelve a ejecutar
# este script: detecta que ya está inicializado y solo desprecinta.
set -euo pipefail
cd "$(dirname "$0")"
INIT_FILE=.vault-init.json   # en .gitignore: NUNCA lo subas a Git

echo "Esperando a que exista el pod vault-0..."
until kubectl -n vault get pod vault-0 >/dev/null 2>&1; do sleep 5; done
kubectl -n vault wait --for=jsonpath='{.status.phase}'=Running pod/vault-0 --timeout=300s

status() { kubectl -n vault exec vault-0 -- vault status -format=json || true; }  # exit 2 = sellado

if [ "$(status | jq -r .initialized)" != "true" ]; then
  kubectl -n vault exec vault-0 -- vault operator init -key-shares=1 -key-threshold=1 -format=json > "$INIT_FILE"
  chmod 600 "$INIT_FILE"
  echo "✔ Vault inicializado. Claves guardadas en bootstrap/$INIT_FILE (no las subas a Git)"
fi

if [ "$(status | jq -r .sealed)" == "true" ]; then
  kubectl -n vault exec vault-0 -- vault operator unseal "$(jq -r '.unseal_keys_b64[0]' "$INIT_FILE")" >/dev/null
  echo "✔ Vault desprecintado"
fi
kubectl -n vault exec vault-0 -- vault status
