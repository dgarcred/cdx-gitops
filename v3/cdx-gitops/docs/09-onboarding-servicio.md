# 09 · Onboarding: dar de alta un servicio nuevo

Tiempo objetivo: **menos de una hora** desde un repo vacío hasta dev.

## 1. Repositorio del servicio

- Crea el repo desde la plantilla (o copia `demo-app`): código, `Dockerfile` sin root y `Jenkinsfile`:
  ```groovy
  @Library('cdx-lib') _
  javaServicePipeline(appName: 'orders-api')
  ```

## 2. Alta en el catálogo (PR a cdx-gitops)

```text
envs/dev/orders-api/app.yaml       envs/dev/orders-api/values.yaml
envs/pre/orders-api/app.yaml       envs/pre/orders-api/values.yaml
envs/pro/orders-api/app.yaml       envs/pro/orders-api/values.yaml
```

`app.yaml`:

```yaml
app: orders-api
team: payments            # debe existir workloads/projects/payments.yaml
goldenPath: web-service
chartRevision: main       # en pre/pro: una versión fijada, p. ej. web-service-v0.1.0
```

`values.yaml` (dev):

```yaml
team: payments
image:
  repository: kind-registry:5000/orders-api
  tag: "0.0.0"            # el primer build de Jenkins lo actualizará
size: small
probes:
  readinessPath: /actuator/health/readiness
  livenessPath: /actuator/health/liveness
  startup: true
secrets:
  - name: db
route:
  enabled: true
  hostname: orders-api-dev.localtest.me
```

Antes de abrir la PR: `./scripts/render.sh dev orders-api`.

## 3. Secretos en Vault

```bash
vault kv put secret/cdx/dev/orders-api/db username=... password=...
```

## 4. Job de Jenkins

Añade un `multibranchPipelineJob('apps/orders-api')` al bloque `04-jobs` de
`platform/values/jenkins.yaml` (o usa un Organization Folder y no hace falta nada).

## 5. ¿Equipo nuevo?

Copia `workloads/projects/payments.yaml` → `workloads/projects/<equipo>.yaml` y ajusta
destinos (`<equipo>-*`) y roles.

## Lista de comprobación

- [ ] Imagen sin root y con etiqueta inmutable
- [ ] Probes en endpoints reales
- [ ] Tamaño elegido con datos (o `small` y revisar a las dos semanas)
- [ ] Secretos en Vault, ninguno en Git
- [ ] Ruta en el Gateway si es HTTP
- [ ] PDB y ≥ 2 réplicas en pro
- [ ] README con propietario y runbook
