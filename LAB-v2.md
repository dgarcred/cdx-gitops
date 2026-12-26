# Laboratorio · Plataforma CDX completa con GitOps

Guía práctica para levantar la plataforma en local, comprobar cada pieza y recorrer el flujo
completo, desde un commit hasta producción. Al terminar tendrás:

- **Dos árboles App of Apps**: herramientas de plataforma y servicios de negocio.
- **Todo desplegado por Argo CD**, incluido el propio Argo CD, Jenkins, Vault, ESO, Kyverno, Istio y el Gateway.
- **Jenkins 100 % como código**: Helm + JCasC + Job DSL + credenciales desde Vault + shared library v2.
- **Golden paths de Helm**: dos library charts y tres arquetipos con schema y tests.
- **Gateway API + Istio ambient** para la entrada y el tráfico entre servicios.
- **CI del repositorio GitOps** en Jenkins y en GitHub Actions.
- **`docs/`** con arquitectura, guías, estándares, runbooks y ADR.

La parte de seguridad y preparación del CKS está en [`LAB-SEC.md`](LAB-SEC.md).

## Repositorios

| Repositorio | Contenido |
|---|---|
| `cdx-gitops` | Este repositorio |
| `jenkins-shared-library` | Shared library `cdx-lib` con los pipelines |
| `demo-app` | Servicio de ejemplo en Spring Boot |

`jenkins-shared-library` y `demo-app` no son públicos. Sin ellos puedes seguir la guía entera
salvo los pipelines de Jenkins (§5).

---

## 0. Antes de empezar

| Sección | Qué | Tiempo |
|---|---|---|
| §1–§4 | Plataforma arrancada con Argo CD, Vault y Jenkins como código | 3–4 h |
| §5 | Pipelines de Jenkins: demo-app, promoción y CI de charts | 1,5 h |
| §6 | Gateway API e Istio ambient (opcional) | 45 min |

### Recursos de tu máquina

La plataforma completa necesita unos **10–12 GB de RAM** para Docker. Si vas justo, desactiva
piezas moviendo su fichero fuera de `platform/apps/` (Argo CD las elimina):

| Para ahorrar | Mueve a `platform/apps-disabled/` |
|---|---|
| ~1,5 GB | `25-istiod.yaml`, `25-istio-cni.yaml`, `25-ztunnel.yaml`, `20-istio-base.yaml`, `40-gateway.yaml`, `60-platform-routes.yaml` (y usa `port-forward` directo a cada servicio) |
| ~0,5 GB | `20-kyverno.yaml`, `35-kyverno-policies.yaml` |

---

## 1. Preparar los repositorios (30 min)

1. **Empieza con un clúster limpio.** Si ya tienes uno llamado `cdx`, este comando lo borra con todo su contenido:
   ```bash
   kind delete cluster --name cdx     # el registro kind-registry puede quedarse
   ```
2. **Haz un fork de `cdx-gitops`** y sustituye el usuario de GitHub:
   ```bash
   git grep -l dgarcred -- .github bootstrap platform workloads \
     | xargs sed -i 's/dgarcred/<tu-usuario>/g'
   ```
   En macOS: `sed -i ''`.
3. **Revisa las versiones de las herramientas.** Ya están fijadas en `platform/apps/`. Para subirlas todas a la última:
   ```bash
   ./scripts/pin-chart-versions.sh
   git diff platform/apps    # las 4 piezas de Istio, con la MISMA versión
   ```
4. **Comprueba la compatibilidad de Gateway API** si cambias la versión de Istio: las *release notes* de Istio indican qué versión soporta. Se fija en `platform/apps/05-gateway-api-crds.yaml`.
5. **Prueba los charts en local:**
   ```bash
   ./scripts/build-chart-deps.sh
   helm lint charts/golden-paths/web-service -f charts/golden-paths/web-service/ci/test-values.yaml
   helm plugin install https://github.com/helm-unittest/helm-unittest   # con Helm 4, añade --verify=false
   helm unittest charts/golden-paths/web-service
   ./scripts/render.sh dev demo-app | less
   ```
6. **Commit y push**, incluidos los `.tgz` de `charts/**/charts/`.

---

## 2. Bootstrap (45 min, casi todo esperar)

Lee antes `docs/02-bootstrap.md` (5 minutos): explica **por qué** cada paso es manual.

```bash
cd cdx-gitops
./bootstrap/00-kind-cluster.sh
./bootstrap/01-argocd.sh
./bootstrap/02-root.sh

# Interfaz de Argo CD (antes de que exista el Gateway):
kubectl -n argocd port-forward svc/argocd-server 8080:80    # http://localhost:8080 · admin
```

**Observa las olas:**

```bash
watch -n5 'kubectl -n argocd get applications -o custom-columns=NAME:.metadata.name,WAVE:.metadata.annotations.argocd\.argoproj\.io/sync-wave,SYNC:.status.sync.status,HEALTH:.status.health.status'
```

La plataforma **se detendrá en la ola de Vault**: Vault arranca sellado y no está *Ready*.
Es intencionado. Entonces:

```bash
./bootstrap/03-vault-init.sh
./bootstrap/04-vault-configure.sh    # te pide usuario y token de GitHub; muestra la contraseña de Jenkins
```

El token de GitHub (*fine-grained*): lectura en `demo-app` y `jenkins-shared-library`,
lectura y escritura (contents + pull requests) en `cdx-gitops`.

**Comprobaciones:**

```bash
kubectl get clustersecretstore vault                     # READY True
kubectl -n jenkins get externalsecret                    # SecretSynced
kubectl -n jenkins get pods                              # jenkins-0 2/2 Running
kubectl -n payments-dev get pods,externalsecret,httproute
```

---

## 3. Acceso por el Gateway (10 min)

```bash
kubectl -n istio-ingress port-forward svc/cdx-gateway-istio 8088:80
```

| URL | Qué |
|---|---|
| http://argocd.localtest.me:8088 | Argo CD |
| http://jenkins.localtest.me:8088 | Jenkins (admin + contraseña del paso 2) |
| http://vault.localtest.me:8088 | Vault (root token: `jq -r .root_token bootstrap/.vault-init.json`) |
| http://demo-app-dev.localtest.me:8088 | demo-app en dev |

`localtest.me` resuelve siempre a `127.0.0.1`: no hace falta tocar `/etc/hosts`.

---

## 4. Jenkins como código: comprobar y entender (30 min)

En Jenkins **no configures nada a mano**. Comprueba que todo viene de Git:

1. **Mensaje del sistema** en la portada → viene de JCasC (`01-system`).
2. *Manage Jenkins → Credentials* → existe `github-pat` → viene de Vault vía ESO (`02-credentials`).
3. *Manage Jenkins → System → Global Trusted Pipeline Libraries* → `cdx-lib` (`03-shared-library`).
4. Carpetas `apps/` y `platform/` con los jobs `apps/demo-app`, `platform/cdx-gitops` y `platform/promote` → Job DSL (`04-jobs`).
5. *Manage Jenkins → Configuration as Code → View Configuration*: el YAML efectivo.

**Ejercicio clave:** cambia el `systemMessage` en `platform/values/jenkins.yaml`, haz push y
observa cómo Argo CD actualiza el ConfigMap y Jenkins recarga la configuración sin que
toques nada.

Lee mientras esperas: `docs/07-ci-jenkins.md`, secciones 1 a 6.

---

## 5. Pipelines (1,5 h)

### 5.1 demo-app: el golden path de CI

1. En `apps/demo-app`, *Scan Multibranch Pipeline Now*.
2. Crea una rama `feature/hola` con un cambio y súbela → solo **build + tests**.
3. Merge a `main` → **imagen + Trivy + SBOM + firma + commit en `envs/dev/demo-app/values.yaml`** → Argo CD despliega en dev → Jenkins abre la **PR `promote/demo-app-pre`** en cdx-gitops.
4. Cuando dev ya use tu imagen de Spring Boot, activa la startup probe en `envs/dev/demo-app/values.yaml`:
   ```yaml
   probes:
     readinessPath: /
     livenessPath: /
     startup: true
   ```
5. Abre http://demo-app-dev.localtest.me:8088: verás el entorno y el usuario de BBDD **que viene de Vault**.
6. Revisa la PR a pre en GitHub: verás el *status check* de la CI de cdx-gitops. Haz merge → pre se despliega solo.
7. Crea la etiqueta `v1.0.0` en demo-app y súbela → el build de la etiqueta **reetiqueta la imagen sin recompilar**, verifica la firma y abre la **PR `promote/demo-app-pro`**.

### 5.2 Promoción a producción

1. Merge de la PR `promote/demo-app-pro` → en Argo CD, `demo-app-pro` queda **OutOfSync** (pro es manual) → *Sync*.
2. Camino excepcional (hotfix, repetir, volver atrás): `platform/promote` → *Build with Parameters* (la primera ejecución solo registra los parámetros) → `APP=demo-app`, `FROM=pre`, `TO=pro` → aprobación (`input`) → PR.
3. Estrategia completa y disparadores: `docs/12-promocion-entre-entornos.md`.
4. Si es viernes por la tarde, la ventana de cambios del AppProject lo bloquea (salvo sync manual).

### 5.3 CI del repositorio GitOps

1. `platform/cdx-gitops` → ejecuta `main`.
2. Rompe algo en una rama (`size: huge` en `envs/dev/demo-app/values.yaml`) y mira en qué stage falla.
3. Compara con la misma CI en GitHub Actions (`.github/workflows/ci.yaml`): sube la rama y abre una PR.

### 5.4 Para profundizar

- `jenkins-shared-library/examples/anatomy/Jenkinsfile`: todas las directivas comentadas.
- `examples/terraform`, `examples/nightly-security-scan`, `examples/matrix`: tres casos de negocio distintos.
- `docs/07-ci-jenkins.md` §7: el método de 8 preguntas para diseñar cualquier pipeline.

---

## 6. Gateway API e Istio ambient (opcional, 45 min)

Carpeta `examples/`:

1. `gateway-api/canary.yaml`: 90/10 por pesos y "fuerza la versión nueva" con una cabecera.
2. `istio/01-verify-mtls.md`: comprueba con `istioctl` que el tráfico va por ztunnel con mTLS.
3. `istio/02-authz-l4.yaml`: denegar por defecto y permitir solo al Gateway y al propio namespace.
4. `istio/03-waypoint-l7.yaml`: permitir GET y denegar DELETE con un waypoint.

Lee `docs/06-networking-gateway-api-istio.md` aunque no hagas los ejercicios.

---

## 7. Siguientes pasos

- **Vault con Terraform** en lugar de `04-vault-configure.sh` (`docs/05`, al final).
- **Un SecretStore por namespace** con un rol de Vault por equipo (multi-tenant de verdad).
- **Observabilidad**: kube-prometheus-stack como nueva Application de plataforma + `ServiceMonitor` en el golden path.
- **Argo Rollouts**: canary automático con análisis de métricas → permitiría automatizar también pro (ADR-0012).
- **Renovate** (`renovate.json` ya está) en tu GitHub para actualizar versiones por PR.
- **Organization Folder** en Jenkins para dar de alta repos automáticamente.
- **Tests de la shared library** con JenkinsPipelineUnit.

---

## 8. Problemas frecuentes

| Pieza | Posible causa | Qué hacer |
|---|---|---|
| Plantillas de los charts | Error de sintaxis de Go templates | `helm template` (§1) indica la línea exacta |
| Job DSL de JCasC | Sintaxis del multibranch según la versión del plugin | Logs de `jenkins-0`; *Manage Jenkins → Configuration as Code → Reload* |
| Imágenes de los pod templates | La etiqueta ya no existe | Cambia a una existente en Docker Hub o ghcr |
| CLI de Kyverno | El formato del fichero de valores cambia entre versiones | `kyverno apply --help` |
| Istio ambient en kind | Los cuatro charts no tienen la misma versión | `kubectl -n istio-system get pods` y logs de `istio-cni` |
| Gateway API e Istio | Versiones incompatibles | Ajusta `platform/apps/05-gateway-api-crds.yaml` |

Más casos en los [runbooks](docs/10-runbooks.md).
