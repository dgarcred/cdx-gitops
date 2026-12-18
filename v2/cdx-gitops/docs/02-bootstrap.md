# 02 · Bootstrap: lo único que se hace a mano

## Por qué hace falta un bootstrap

GitOps tiene un problema del huevo y la gallina: **Argo CD no puede instalarse a sí mismo
antes de existir**, y **Vault no puede guardar sus propias claves maestras**. Por eso hay
un pequeño conjunto de pasos manuales. El objetivo es que sean **pocos, idempotentes y
documentados**, y que después de ellos todo lo demás salga de Git.

| Paso | Script | Por qué no puede ser GitOps | Cómo se hace en producción |
|---|---|---|---|
| 0. Clúster | `00-kind-cluster.sh` | No hay clúster donde ejecutar nada | Terraform / Cluster API / instalador de OpenShift |
| 1. Argo CD | `01-argocd.sh` | Argo CD aún no existe | Terraform (provider helm) o el operador OpenShift GitOps |
| 2. Raíz | `02-root.sh` | Hay que decirle a Argo CD qué repo vigilar | Igual, o incluido en el paso 1 |
| 3. Init/unseal de Vault | `03-vault-init.sh` | Genera las claves maestras (no pueden estar en Git) | **Auto-unseal** con KMS (AWS/GCP/Azure) o Vault Transit |
| 4. Configurar Vault | `04-vault-configure.sh` | Necesita el root token | **Terraform** (provider vault) o Vault Config Operator, por PR |

## Paso a paso

```bash
# Requisitos: docker, kind, kubectl, helm, yq (mikefarah v4), jq, argocd (CLI)
./bootstrap/00-kind-cluster.sh
./scripts/pin-chart-versions.sh && git commit -am "chore: fijar versiones" && git push
./bootstrap/01-argocd.sh
./bootstrap/02-root.sh

# La plataforma avanza ola a ola y se DETIENE en Vault (está sellado: no está Ready).
argocd app list            # o la interfaz: kubectl -n argocd port-forward svc/argocd-server 8080:80

./bootstrap/03-vault-init.sh       # inicializa y desprecinta
./bootstrap/04-vault-configure.sh  # KV, auth kubernetes, políticas, secretos semilla

# A partir de aquí la sincronización continúa sola: secret stores → Jenkins → servicios.
```

## Qué observar mientras arranca (muy didáctico)

```bash
watch -n5 'kubectl -n argocd get applications -o custom-columns=NAME:.metadata.name,WAVE:.metadata.annotations.argocd\.argoproj\.io/sync-wave,SYNC:.status.sync.status,HEALTH:.status.health.status'
```

Verás las olas en orden: `-30` (Argo CD, CRDs de Gateway API) → `-20` (Istio base, Kyverno,
ESO) → `-15` (istiod, CNI, ztunnel) → `-10` (Vault, políticas) → `-5` (SecretStore, Gateway) →
`-3` (secretos de Jenkins) → `0` (Jenkins) → `5` (rutas).

## Si reinicias Docker o el portátil

Vault vuelve a arrancar **sellado** (es su comportamiento por diseño). Ejecuta de nuevo
`./bootstrap/03-vault-init.sh`: detecta que ya está inicializado y solo desprecinta.

## El fichero `.vault-init.json`

Contiene la clave de desprecintado y el root token. **Nunca a Git** (está en `.gitignore`).
En producción: las claves se reparten entre varias personas (Shamir 5/3) o no existen
porque se usa auto-unseal, y el root token se revoca tras la configuración inicial.
