# 08 · Estándares de la plataforma

Cada estándar indica **cómo se hace cumplir**. Un estándar sin control automático es una
recomendación.

Leyenda: 🤖 automático (bloquea) · 👀 automático (avisa) · 📝 revisión en PR · 📖 recomendación

## Despliegue y workloads

| Estándar | Por qué | Control |
|---|---|---|
| Todo se despliega con Argo CD desde Git | Trazabilidad, rollback, sin drift | 🤖 Sin credenciales de clúster fuera de Argo CD |
| Servicios con un golden path (`web-service`, `worker`, `cronjob`) | Consistencia y seguridad por defecto | 📝 `app.yaml` en la PR |
| Etiquetas de imagen inmutables, nunca `latest` | Trazabilidad y rollback | 🤖 Chart (`fail`) + schema + Kyverno |
| Requests de CPU/memoria y límite de memoria | Scheduling correcto, proteger los nodos | 🤖 Kyverno `require-resources` |
| Sin límite de CPU (salvo justificación) | Evitar throttling | 📖 Perfiles del chart |
| Contenedores sin root, sin escalada, sin capabilities | Superficie de ataque mínima; requisito de OpenShift | 🤖 Chart + Kyverno `require-non-root` + PSA `restricted` |
| Etiquetas `team` y `app.kubernetes.io/*` | Propiedad, costes, observabilidad | 🤖 Kyverno `require-labels` |
| Readiness y liveness probes en servicios HTTP | Despliegues sin caídas, autorreparación | 🤖 Golden path |
| Imágenes solo de registros aprobados | Cadena de suministro | 👀 Kyverno `restrict-registries` (Audit → Enforce) |
| PDB y ≥ 2 réplicas en pro | Disponibilidad ante mantenimientos de nodos | 📝 Values de pro |
| Una ServiceAccount por servicio, sin token montado | Identidad mínima (mTLS de Istio, Vault) | 🤖 Golden path |

## Configuración y secretos

| Estándar | Control |
|---|---|
| Ningún secreto en Git (ni cifrado "a mano") | 🤖 Secret scanning en CI (gitleaks) 📝 revisión |
| Secretos en Vault con la ruta `cdx/<entorno>/<servicio>/<nombre>` | 🤖 Golden path |
| Configuración por entorno en `envs/<entorno>/` | 📝 |
| Rotación documentada; secretos de BBDD dinámicos cuando sea posible | 📖 |

## Red y seguridad en tiempo de ejecución

| Estándar | Control |
|---|---|
| Exposición solo por el Gateway compartido con HTTPRoute | 🤖 Gateway `allowedRoutes` por etiqueta |
| Todos los servicios en el mesh (ambient): mTLS | 🤖 Etiqueta de namespace del ApplicationSet |
| Denegar por defecto y permitir explícitamente (AuthorizationPolicy) | 📖 → 🤖 cuando se generalice |

## CI/CD

| Estándar | Control |
|---|---|
| Pipeline desde una plantilla de `cdx-lib` | 📝 Jenkinsfile de 2–5 líneas |
| Tests unitarios obligatorios en cada PR | 🤖 Pipeline |
| Sin secretos en el código ni en el historial | 🤖 gitleaks en cada build y en la CI de cdx-gitops |
| Dockerfile según buenas prácticas | 🤖 hadolint + Trivy config |
| Dependencias sin vulnerabilidades críticas | 🤖 Trivy fs (SCA) |
| Escaneo de imagen: 0 vulnerabilidades críticas con solución | 🤖 Trivy (quality gate) |
| Toda imagen de main con SBOM y firmada; despliegue por digest | 🤖 Pipeline + chart (`image.digest`) + Kyverno `verifyImages` (Audit → Enforce) |
| Una versión no llega a pre/pro sin pasar por el entorno anterior | 🤖 `check-promotion-order.sh` en la CI |
| Build once, deploy many: la misma imagen en todos los entornos | 🤖 `promotePipeline` |
| dev automático; pre y pro por Pull Request; pro con sync manual y ventana de cambios | 🤖 ApplicationSet + AppProject |
| Agentes efímeros, controlador sin ejecutores | 🤖 JCasC |

## Clúster

| Estándar | Control |
|---|---|
| Configuración conforme al CIS Kubernetes Benchmark | 👀 kube-bench periódico (Compliance Operator en OpenShift) |
| Auditoría del API server activa (Secrets solo con metadatos) | 🤖 Configuración del plano de control |
| Secrets cifrados en etcd (KMS en producción) | 🤖 EncryptionConfiguration |
| Sin `cluster-admin` para personas en el día a día; RBAC por equipo | 📝 Revisión trimestral |

## Git y versionado

| Estándar | Control |
|---|---|
| Trunk-based: ramas cortas, `main` siempre desplegable | 📝 |
| `main` protegida: PR con revisión y CI en verde | 🤖 Branch protection |
| Commits convencionales (`feat:`, `fix:`, `chore:`…) | 👀 commitlint / pre-commit |
| SemVer para servicios, charts y librerías | 📝 |
| CODEOWNERS: plataforma revisa `platform/` y `charts/`; cada equipo, sus `envs/` | 🤖 GitHub |

## Observabilidad (siguiente fase)

| Estándar | Control |
|---|---|
| Logs en JSON a stdout | 📖 |
| Métricas en `/metrics` (Prometheus) y `ServiceMonitor` desde el golden path | 📖 → 🤖 |
| Propagación de trazas (OpenTelemetry, cabeceras W3C) | 📖 |
| SLO por servicio crítico con alertas por *burn rate* | 📖 |

## Documentación

| Estándar | Control |
|---|---|
| Decisiones relevantes en un ADR | 📝 |
| README por servicio (qué hace, propietario, runbook) | 📝 Plantilla de repo |
| Runbook para cada alerta | 📝 |

## Cómo se mide el éxito de la plataforma (DORA)

| Métrica | Fuente |
|---|---|
| Frecuencia de despliegue | Commits de Jenkins en `envs/*` / syncs de Argo CD |
| Lead time (commit → producción) | Fecha del commit vs fecha del sync en pro |
| Tasa de fallos en los cambios | Reverts y rollbacks en `envs/pro` |
| Tiempo de recuperación | Incidencias |

Además, la adopción: porcentaje de servicios en golden paths y en la última versión del estándar.

## Cómo se cambia un estándar

1. PR con el cambio (chart, librería, política) y un ADR si cambia una decisión.
2. Las políticas nuevas entran en **Audit**, se revisan los PolicyReports y pasan a **Enforce**.
3. Se comunica a los equipos con fecha y guía de migración.
