#!/usr/bin/env bash
# Configura Vault: motor KV, autenticación Kubernetes, políticas, roles y secretos semilla.
#
# Idempotente: se puede ejecutar varias veces.
# En producción, esta configuración también sería código: Terraform (provider "vault")
# o el Vault Config Operator, revisada por merge request. Aquí es un script para ir rápido;
# hacerlo con Terraform es un buen ejercicio extra (ver docs/05).
set -euo pipefail
cd "$(dirname "$0")"
ROOT_TOKEN=$(jq -r .root_token .vault-init.json)
v() { kubectl -n vault exec -i vault-0 -- env VAULT_TOKEN="$ROOT_TOKEN" vault "$@"; }

# 1. Motor de secretos KV v2 en "secret/"
v secrets list -format=json | jq -e '."secret/"' >/dev/null || v secrets enable -path=secret kv-v2

# 2. Autenticación Kubernetes: los pods se autentican con su ServiceAccount
v auth list -format=json | jq -e '."kubernetes/"' >/dev/null || v auth enable kubernetes
v write auth/kubernetes/config kubernetes_host="https://kubernetes.default.svc:443"

# 3. Política de solo lectura para ESO, limitada al árbol cdx/
v policy write eso-read - <<'HCL'
path "secret/data/cdx/*"     { capabilities = ["read"] }
path "secret/metadata/cdx/*" { capabilities = ["read", "list"] }
HCL

# 4. Rol: solo la SA external-secrets del namespace external-secrets obtiene esa política
v write auth/kubernetes/role/external-secrets \
  bound_service_account_names=external-secrets \
  bound_service_account_namespaces=external-secrets \
  policies=eso-read ttl=1h

# 5. Secretos semilla (convención de rutas: cdx/<entorno|platform>/<app>/<nombre>)
read -rp "Usuario de GitHub: " GH_USER
read -rsp "GitHub token (fine-grained, escritura solo en cdx-gitops y lectura en tus repos): " GH_TOKEN; echo
JENKINS_PASS=$(openssl rand -base64 18)

v kv put secret/cdx/platform/jenkins/admin username=admin password="$JENKINS_PASS" >/dev/null
v kv put secret/cdx/platform/jenkins/github username="$GH_USER" token="$GH_TOKEN" >/dev/null
for env in dev pre pro; do
  v kv put secret/cdx/$env/demo-app/db username="demo_$env" password="$(openssl rand -hex 12)" >/dev/null
done

echo "✔ Vault configurado"
echo "  Jenkins → usuario: admin  contraseña: $JENKINS_PASS  (también en Vault: secret/cdx/platform/jenkins/admin)"
echo "  Root token (solo para el lab): jq -r .root_token bootstrap/.vault-init.json"
