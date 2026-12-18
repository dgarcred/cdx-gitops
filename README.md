# cdx-gitops

Repositorio GitOps de la plataforma **CDX** (laboratorio de un Centro de Excelencia DevOps).

Todo lo que corre en el clúster se declara aquí y lo despliega **Argo CD**. A mano solo se hace el *bootstrap* (crear el clúster, instalar Argo CD una vez, aplicar la raíz e inicializar Vault). Ver [`docs/02-bootstrap.md`](docs/02-bootstrap.md).

## Mapa rápido

| Carpeta | Qué contiene |
|---|---|
| `bootstrap/` | Lo único que se aplica a mano: clúster, Argo CD, raíz y Vault |
| `platform/` | Árbol **App of Apps de plataforma**: herramientas (Argo CD, Istio, Gateway API, Kyverno, Vault, ESO, Jenkins) |
| `workloads/` | Árbol **App of Apps de negocio**: AppProjects por equipo y ApplicationSet de servicios |
| `envs/` | Catálogo de servicios: un `app.yaml` + `values.yaml` por servicio y entorno |
| `charts/libs/` | Library charts (`cdx-common`, `cdx-workloads`) |
| `charts/golden-paths/` | Charts "arquetipo": `web-service`, `worker`, `cronjob` |
| `ci/` | Pipeline de CI de este repositorio (Jenkins) |
| `.github/workflows/` | La misma CI en GitHub Actions |
| `scripts/` | Utilidades (fijar versiones, construir dependencias, renderizar) |
| `docs/` | Arquitectura, guías, estándares y ADR |

## Empezar

Requisitos: `docker`, `kind`, `kubectl`, `helm` (v3.13+), **`yq` de mikefarah (v4)**, `jq` y la CLI `argocd`.

1. Sustituye el usuario de GitHub en todo el repositorio:
   ```bash
   grep -rl CHANGE_ME . | xargs sed -i 's/CHANGE_ME/<tu-usuario-github>/g'
   ```
2. Fija las versiones de los charts de plataforma: `./scripts/pin-chart-versions.sh`
3. Construye las dependencias de los charts: `./scripts/build-chart-deps.sh`
4. Haz commit y push, y sigue [`docs/02-bootstrap.md`](docs/02-bootstrap.md).
