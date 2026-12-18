# 10 · Runbooks

Método para cualquier incidencia: **qué veo → qué miro → causa probable → solución → cómo
evitar que se repita**.

## Argo CD

| Síntoma | Qué mirar | Causa probable |
|---|---|---|
| App `OutOfSync` permanente | `argocd app diff <app>` | Un controlador modifica un campo → `ignoreDifferences`; o cambio manual sin selfHeal |
| App `Progressing` sin fin | `argocd app get <app>`, recursos no sanos | Pod no Ready, PVC pendiente, Vault sellado |
| `ComparisonError` | Mensaje de la app | Error de render (values, schema, dependencia de chart no vendorizada) |
| La plataforma no avanza de ola | `kubectl -n argocd get applications` (WAVE, HEALTH) | La ola anterior no está Healthy (falta health check de `Application` o una herramienta no arranca) |
| `permission denied` al sincronizar | AppProject | Destino o recurso no permitido para ese proyecto |
| Un usuario no ve logs | RBAC del AppProject | En Argo CD 3 hace falta el permiso explícito `logs, get` |

## Vault / ESO

| Síntoma | Qué mirar | Causa probable |
|---|---|---|
| `vault-0` Running pero 0/1 Ready | `vault status` | Sellado (tras reinicio) → `bootstrap/03-vault-init.sh` |
| ClusterSecretStore `InvalidProviderConfig` | `kubectl describe clustersecretstore vault` | Rol o auth/kubernetes de Vault mal configurado |
| ExternalSecret `SecretSyncedError` | `kubectl describe externalsecret` | Ruta inexistente en Vault o política sin permiso |
| El pod no ve el nuevo valor | — | Las variables de entorno se leen al arrancar: `rollout restart` o Reloader |

## Gateway / Istio

| Síntoma | Qué mirar | Causa probable |
|---|---|---|
| 404 desde el Gateway | `kubectl get httproute -A`, `status` | Hostname distinto, ruta no aceptada |
| HTTPRoute `NotAllowedByListeners` | Etiquetas del namespace | Falta `cdx.io/gateway-access=true` |
| HTTPRoute `RefNotPermitted` | ReferenceGrant | Backend en otro namespace sin ReferenceGrant |
| `503` / conexión rechazada entre servicios | AuthorizationPolicy, logs de ztunnel | Política deniega; servicio sin endpoints |
| Pods fuera del mesh | `istioctl ztunnel-config workloads` | Namespace sin `istio.io/dataplane-mode=ambient` |

## Kubernetes (los clásicos)

| Síntoma | Qué mirar | Causa |
|---|---|---|
| `ImagePullBackOff` | eventos del pod | Etiqueta inexistente, registro inaccesible, sin pull secret |
| `CrashLoopBackOff` | `logs --previous` | Error de la app, config/secreto ausente, liveness agresiva |
| `OOMKilled` (exit 137) | `describe pod` | Límite de memoria bajo o fuga |
| `Pending` | eventos | Sin recursos, cuota agotada, PVC sin enlazar, taints |
| Running 0/1 Ready | readiness probe | Endpoint de readiness falla |
| Rechazado al crear | mensaje de admisión | Política de Kyverno (lee el mensaje: dice qué falta) |

## Jenkins

Ver la tabla de problemas habituales en [07-ci-jenkins](07-ci-jenkins.md#11-problemas-habituales).
