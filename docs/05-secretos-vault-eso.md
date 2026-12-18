# 05 · Secretos: Vault + External Secrets Operator

## El flujo

```mermaid
sequenceDiagram
  participant P as Persona / pipeline
  participant V as Vault (KV v2)
  participant E as External Secrets Operator
  participant K as Kubernetes
  participant A as Pod del servicio

  P->>V: vault kv put secret/cdx/dev/demo-app/db ...
  E->>V: login con su ServiceAccount (auth/kubernetes, rol external-secrets)
  V-->>E: token de corta duración (política eso-read)
  E->>V: lee secret/data/cdx/dev/demo-app/db
  E->>K: crea/actualiza Secret demo-app-db (cada refreshInterval)
  A->>K: envFrom: secretRef demo-app-db
```

En Git solo hay **referencias** (`ExternalSecret`: "quiero el secreto X de la ruta Y"),
**nunca valores**.

## Por qué ESO y no el Vault Agent Injector

| | External Secrets Operator | Vault Agent Injector (sidecar) |
|---|---|---|
| Cómo llega el secreto | Secret de Kubernetes estándar | Fichero escrito por un sidecar |
| Cambios en la app | Ninguno (env/volumen normal) | Leer ficheros / plantillas |
| Funciona con cualquier chart/operador | Sí (todo consume Secrets) | No siempre |
| Proveedores | Vault, AWS SM, GCP SM, Azure KV… | Solo Vault |
| Contra | El secreto existe en etcd (cifrar etcd, RBAC estricto) | Sidecar por pod (recursos) |

Para la plataforma, ESO gana por **simplicidad y portabilidad**. Mitigación del "secreto
en etcd": cifrado de etcd en reposo y RBAC que impida a los equipos leer Secrets ajenos.

## El "secret zero"

¿Cómo se autentica ESO en Vault sin guardar un token? Con **auth/kubernetes**: ESO
presenta el token de su ServiceAccount; Vault lo valida contra la API de Kubernetes
(TokenReview) y, si la SA y el namespace coinciden con el rol, emite un token de corta
duración. No hay ninguna credencial estática que robar.

El único "secret zero" real son las claves de desprecintado y el root token del bootstrap
(ver [02](02-bootstrap.md)); en producción se eliminan con auto-unseal y revocando el root token.

## Convención de rutas

```text
secret/cdx/<entorno>/<servicio>/<nombre>     → secretos de servicios
secret/cdx/platform/<herramienta>/<nombre>   → secretos de la plataforma
```

El golden path la aplica sola: `secrets: [{name: db}]` en el servicio `demo-app` de `dev`
lee `cdx/dev/demo-app/db` y crea el Secret `demo-app-db`.

## Modelo de seguridad: laboratorio vs producción

**Laboratorio:** un `ClusterSecretStore` compartido; la política de Vault limita a `cdx/*`.
Cualquier namespace podría pedir cualquier ruta bajo `cdx/`.

**Producción multi-equipo:**

1. Un `SecretStore` **por namespace** (`payments-dev`), autenticado con una SA de ese namespace.
2. Un rol de Vault por equipo y entorno: `bound_service_account_namespaces=payments-dev`
   con política `secret/data/cdx/dev/payments-*`.
3. Así, aunque un equipo escriba la ruta de otro, Vault deniega la lectura.
4. Kyverno puede impedir que los equipos usen `ClusterSecretStore` en sus ExternalSecrets.

## Rotación

1. Se cambia el valor en Vault.
2. ESO actualiza el Secret en el siguiente `refreshInterval` (o forzándolo con una anotación).
3. El pod **no** relee variables de entorno: hace falta reiniciarlo (Stakater Reloader lo
   automatiza) o montar el secreto como volumen y que la app lo relea.
4. Mejor aún para bases de datos: **secretos dinámicos** (motor `database` de Vault):
   credenciales únicas por consumidor con caducidad automática.

## Configuración de Vault como código (ejercicio)

`bootstrap/04-vault-configure.sh` es imperativo para ir rápido. La versión profesional
es Terraform con el provider `hashicorp/vault`:

```hcl
resource "vault_mount" "kv" {
  path = "secret"
  type = "kv-v2"
}

resource "vault_auth_backend" "kubernetes" {
  type = "kubernetes"
}

resource "vault_kubernetes_auth_backend_config" "this" {
  backend         = vault_auth_backend.kubernetes.path
  kubernetes_host = "https://kubernetes.default.svc:443"
}

resource "vault_policy" "eso_read" {
  name   = "eso-read"
  policy = <<-EOT
    path "secret/data/cdx/*"     { capabilities = ["read"] }
    path "secret/metadata/cdx/*" { capabilities = ["read", "list"] }
  EOT
}

resource "vault_kubernetes_auth_backend_role" "eso" {
  backend                          = vault_auth_backend.kubernetes.path
  role_name                        = "external-secrets"
  bound_service_account_names      = ["external-secrets"]
  bound_service_account_namespaces = ["external-secrets"]
  token_policies                   = [vault_policy.eso_read.name]
  token_ttl                        = 3600
}
```

Ejecútalo con un `port-forward` a Vault (`VAULT_ADDR=http://127.0.0.1:8200`) y el root token.
Así también practicas Terraform, y encaja en el pipeline de Terraform de
`jenkins-shared-library/examples/terraform`.

## Comandos útiles

```bash
ROOT=$(jq -r .root_token bootstrap/.vault-init.json)
kubectl -n vault exec vault-0 -- env VAULT_TOKEN=$ROOT vault kv get secret/cdx/dev/demo-app/db
kubectl get clustersecretstore vault                    # STATUS Valid / READY True
kubectl -n payments-dev get externalsecret              # SecretSynced
kubectl -n payments-dev describe externalsecret demo-app-db   # eventos si falla
```
