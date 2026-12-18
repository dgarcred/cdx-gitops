# Laboratorio v2 · Plataforma CDX completa con GitOps

> **v3:** a esta guía se suma `LAB-SEC.md` (seguridad y CKS) y la promoción por PR
> (`cdx-gitops/docs/12-promocion-entre-entornos.md`). El registro de imágenes ahora se
> llama igual en todas partes: `kind-registry:5000`.

Evolución del laboratorio de la entrevista con Hiberus (SICPA), viernes 11 de diciembre.
Partes de lo que ya tienes (Lab 3, Jenkins) y llegas a una plataforma como la de un equipo
de plataforma real:

- **Dos árboles App of Apps**: herramientas de plataforma y servicios de negocio.
- **Todo desplegado por Argo CD**, incluido el propio Argo CD, Jenkins, Vault, ESO, Kyverno, Istio y el Gateway.
- **Jenkins 100 % como código**: Helm + JCasC + Job DSL + credenciales desde Vault + shared library v2.
- **Golden paths de Helm**: dos library charts y tres arquetipos con schema y tests.
- **Gateway API + Istio ambient** para la entrada y el tráfico entre servicios.
- **CI del repositorio GitOps** en Jenkins y en GitHub Actions.
- **`docs/`** con arquitectura, guías, estándares, runbooks, preguntas de entrevista y 12 ADR.

## Contenido del paquete

```text
cdx-platform-v2/
├── LAB-v2.md                  ← esta guía
├── cdx-gitops/                ← sustituye a tu repo cdx-gitops
├── jenkins-shared-library/    ← sustituye a tu shared library (v2)
└── demo-app/                  ← Jenkinsfile, Dockerfile y controlador actualizados
```

---

## 0. Antes de empezar: sé realista con el tiempo

Hoy es miércoles por la tarde y la entrevista es el viernes. **No intentes montarlo todo.**
Lo que más puntúa en la entrevista es poder **explicar** el diseño con seguridad, y eso lo
da sobre todo leer `cdx-gitops/docs/` y practicar en voz alta.

| Cuándo | Qué | Tiempo |
|---|---|---|
| **Miércoles noche** | §1–§4: plataforma arrancada con Argo CD, Vault y Jenkins como código | 3–4 h |
| **Jueves tarde (1.ª parte)** | §5: pipelines de Jenkins (demo-app, promoción, CI de charts) | 1,5 h |
| **Jueves tarde (2.ª parte)** | Leer `docs/07`, `docs/11` y los ADR + simulacro conmigo | 1,5 h |
| **Viernes** | Repaso de `docs/11-preguntas-entrevista.md`. Nada nuevo | 30 min |
| *Opcional / después* | §6 Istio y Gateway avanzado, §7 extras | — |

**Regla del jueves:** si a las 20:00 algo de la infraestructura sigue fallando, para. Te
sirve más un simulacro que pelearte con un pod. Todo lo que no funcione puedes explicarlo
igual de bien con los ficheros y los ADR delante.

### Recursos de tu máquina

La plataforma completa necesita unos **10–12 GB de RAM** para Docker. Si vas justo, desactiva
piezas moviendo su fichero fuera de `platform/apps/` (Argo CD las elimina):

| Para ahorrar | Mueve a `platform/apps-disabled/` |
|---|---|
| ~1,5 GB | `25-istiod.yaml`, `25-istio-cni.yaml`, `25-ztunnel.yaml`, `20-istio-base.yaml`, `40-gateway.yaml`, `60-platform-routes.yaml` (y usa `port-forward` directo a cada servicio) |
| ~0,5 GB | `20-kyverno.yaml`, `35-kyverno-policies.yaml` |

---

## 1. Preparar los repositorios (30 min)

1. **Empieza con un clúster limpio.** La estructura cambia mucho respecto a la v1:
   ```bash
   kind delete cluster --name cdx     # el registro kind-registry puede quedarse
   ```
2. **Sustituye el contenido** de tus tres repositorios por el de este paquete
   (`cdx-gitops`, `jenkins-shared-library` y `demo-app`; en demo-app conserva tu código
   Spring Boot y copia `src-snippets/HelloController.java`).
3. **Pon tu usuario de GitHub** en los tres repos:
   ```bash
   for r in cdx-gitops jenkins-shared-library demo-app; do
     (cd $r && grep -rl CHANGE_ME . | xargs sed -i 's/CHANGE_ME/<tu-usuario>/g')
   done
   ```
   En macOS: `sed -i ''`.
4. **Fija las versiones de las herramientas** (consulta los repos de Helm y escribe la última versión en cada Application):
   ```bash
   cd cdx-gitops
   ./scripts/pin-chart-versions.sh
   git diff platform/apps    # revisa: las 4 piezas de Istio con la MISMA versión
   ```
5. **Revisa la compatibilidad de Gateway API** con tu versión de Istio: `platform/apps/05-gateway-api-crds.yaml` está fijado en `v1.3.0`. Comprueba en las *release notes* de Istio qué versión de Gateway API soporta y ajústalo.
6. **Construye y prueba los charts en local** (esto valida mis plantillas, que no he podido ejecutar):
   ```bash
   ./scripts/build-chart-deps.sh
   helm lint charts/golden-paths/web-service -f charts/golden-paths/web-service/ci/test-values.yaml
   helm plugin install https://github.com/helm-unittest/helm-unittest
   helm unittest charts/golden-paths/web-service
   ./scripts/render.sh dev demo-app | less
   ```
   Si algo falla, pásame el error: es el punto donde es más probable que haya que ajustar algo.
7. **Commit y push** de los tres repos (incluidos los `.tgz` de `charts/**/charts/`).

---

## 2. Bootstrap (45 min, casi todo esperar)

Lee antes `cdx-gitops/docs/02-bootstrap.md` (5 minutos): explica **por qué** cada paso es manual.

```bash
cd cdx-gitops
./bootstrap/00-kind-cluster.sh
./bootstrap/01-argocd.sh
./bootstrap/02-root.sh

# Interfaz de Argo CD (antes de que exista el Gateway):
kubectl -n argocd port-forward svc/argocd-server 8080:80    # http://localhost:8080 · admin
```

**Observa las olas** (es material de entrevista):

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
toques nada. Eso es "Jenkins como código" en 30 segundos de demostración.

Lee mientras esperas: `docs/07-ci-jenkins.md`, secciones 1 a 6.

---

## 5. Pipelines (jueves, 1,5 h)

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
3. Estrategia completa y disparadores: `cdx-gitops/docs/12-promocion-entre-entornos.md`.
4. Si es viernes por la tarde, la ventana de cambios del AppProject lo bloquea (salvo sync manual). Buen detalle para contar.

### 5.3 CI del repositorio GitOps

1. `platform/cdx-gitops` → ejecuta `main`.
2. Rompe algo en una rama (`size: huge` en `envs/dev/demo-app/values.yaml`) y mira en qué stage falla.
3. Compara con la misma CI en GitHub Actions (`.github/workflows/ci.yaml`): sube la rama y abre una PR.

### 5.4 Leer y explicar

- `jenkins-shared-library/examples/anatomy/Jenkinsfile`: todas las directivas comentadas. Léelo entero.
- `examples/terraform`, `examples/nightly-security-scan`, `examples/matrix`: tres casos de negocio distintos.
- `docs/07-ci-jenkins.md` §7: el método de 8 preguntas para diseñar cualquier pipeline en la entrevista.

---

## 6. Gateway API e Istio ambient (opcional, 45 min)

Carpeta `cdx-gitops/examples/`:

1. `gateway-api/canary.yaml`: 90/10 por pesos y "fuerza la versión nueva" con una cabecera.
2. `istio/01-verify-mtls.md`: comprueba con `istioctl` que el tráfico va por ztunnel con mTLS.
3. `istio/02-authz-l4.yaml`: denegar por defecto y permitir solo al Gateway y al propio namespace.
4. `istio/03-waypoint-l7.yaml`: permitir GET y denegar DELETE con un waypoint.

Lee `docs/06-networking-gateway-api-istio.md` aunque no hagas los ejercicios.

---

## 7. Extras para después de la entrevista

- **Vault con Terraform** en lugar de `04-vault-configure.sh` (`docs/05`, al final): practicas Terraform, tu punto más débil.
- **Un SecretStore por namespace** con un rol de Vault por equipo (multi-tenant de verdad).
- **Observabilidad**: kube-prometheus-stack como nueva Application de plataforma + `ServiceMonitor` en el golden path.
- **Argo Rollouts**: canary automático con análisis de métricas → permitiría automatizar también pro (ADR-0012).
- **Renovate** (`renovate.json` ya está) en tu GitHub para actualizar versiones por PR.
- **Organization Folder** en Jenkins para dar de alta repos automáticamente.
- **Tests de la shared library** con JenkinsPipelineUnit.

---

## 8. Lo que no he podido probar (y cómo actuar)

He escrito y revisado todo con cuidado, pero aquí no tengo Docker ni Helm. Lo más
probable es que haya que ajustar alguno de estos puntos:

| Pieza | Riesgo | Si falla |
|---|---|---|
| Plantillas de los charts | Un error de sintaxis de Go templates | `helm template` (§1.6) te dice la línea exacta: pásamela |
| Job DSL de JCasC | Sintaxis del multibranch según la versión del plugin | Logs de `jenkins-0`; *Manage Jenkins → Configuration as Code → Reload* |
| Versiones de imágenes en los pod templates | Alguna etiqueta puede no existir | Cambia por una existente en Docker Hub/ghcr |
| Formato del fichero de valores de la CLI de Kyverno | Cambia entre versiones | `kyverno apply --help`; o quita ese stage del CI |
| Istio ambient en kind | Necesita los cuatro charts con la misma versión | `kubectl -n istio-system get pods` y logs de `istio-cni` |
| Gateway API CRDs vs Istio | Incompatibilidad de versiones | Ajusta `v1.3.0` a la que indique Istio |

**Para el viernes:** aunque una pieza no termine de funcionar, el diseño, las decisiones y su
justificación están en `docs/`. En una entrevista eso es lo que cuenta: saber *por qué*.

---

## 9. Qué contar en la entrevista (resumen de 1 minuto)

> "He montado un laboratorio que replica lo que haría en un Centro de Excelencia DevOps. Todo
> se despliega con Argo CD desde Git con App of Apps en dos árboles: herramientas de
> plataforma y servicios de negocio. A mano solo el bootstrap: clúster, Argo CD una vez, la
> raíz e inicializar Vault. Jenkins está gestionado como código (Helm, JCasC, Job DSL,
> credenciales desde Vault con External Secrets) y solo hace CI: los pipelines salen de una
> shared library con plantillas por tipo de software y terminan actualizando Git. Los
> servicios se despliegan con golden paths de Helm basados en library charts, con schema y
> tests. La entrada es Gateway API implementada por Istio en modo ambient, que además da mTLS
> entre servicios, y Kyverno aplica los estándares. Cada decisión está documentada en un ADR."
