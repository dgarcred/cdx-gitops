# 04 · Golden paths con Helm

## Qué es un golden path

Un **golden path** es *la forma recomendada y soportada* de hacer algo en la plataforma.
No es una obligación: es el camino más cómodo, que además ya cumple el estándar
(seguridad, observabilidad, recursos). Si el camino fácil es el correcto, los equipos lo
siguen sin necesidad de imponerlo.

Aquí hay golden paths para **desplegar** (charts de Helm) y para **construir** (pipelines
de la shared library de Jenkins, ver [07](07-ci-jenkins.md)).

## Arquitectura de charts en tres niveles

```text
           ┌───────────────────────────────┐
nivel 3    │ envs/<env>/<app>/values.yaml  │  ← el servicio: solo lo que le diferencia
           └──────────────┬────────────────┘
           ┌──────────────▼────────────────┐
nivel 2    │ golden-paths/web-service      │  ← arquetipo: qué objetos y qué defaults
           │ golden-paths/worker           │     (+ values.schema.json = contrato)
           │ golden-paths/cronjob          │
           └──────────────┬────────────────┘
           ┌──────────────▼────────────────┐
nivel 1    │ libs/cdx-workloads            │  ← CÓMO se construye cada objeto
           │   └─ libs/cdx-common          │  ← helpers: nombres, etiquetas, imagen, tamaños
           └───────────────────────────────┘
```

| Nivel | Responsable | Cambia… |
|---|---|---|
| `cdx-common` | Plataforma | Muy poco (convenciones) |
| `cdx-workloads` | Plataforma | Cuando mejora el estándar (p. ej. añadir topologySpread) |
| golden paths | Plataforma | Al añadir capacidades o cambiar defaults |
| values del servicio | Equipo | Cada despliegue |

**¿Por qué dos librerías?** `cdx-common` no genera objetos: solo convenciones (nombres,
etiquetas, validaciones). `cdx-workloads` genera objetos Kubernetes usando esas
convenciones. Otro chart (p. ej. uno de un operador) podría reutilizar `cdx-common` para
tener las mismas etiquetas sin heredar los objetos.

## Library chart: qué es exactamente

Un chart con `type: library` no se puede instalar: solo aporta plantillas con nombre
(`define`). Quien lo usa las incluye con `include`:

```yaml
# charts/golden-paths/web-service/templates/deployment.yaml
{{ include "cdx.deployment" . }}
```

## El contrato del golden path

`values.schema.json` valida los values **antes** de renderizar: tipos, obligatorios,
enumerados (`size` ∈ small/medium/large/custom, `environment` ∈ dev/pre/pro), etiqueta
distinta de `latest`. Un error en los values de un servicio falla en la CI de la PR, no
en el clúster.

Además, las plantillas validan con `required` y `fail` (mensajes claros que empiezan por
`cdx:`).

## Lo que el estándar da "gratis" a cada servicio

| Capacidad | Cómo |
|---|---|
| Etiquetas `app.kubernetes.io/*`, `team`, `cdx.io/environment` | `cdx.labels` |
| Sin root, sin escalada, sin capabilities, seccomp | `cdx.podSecurityContext` / `cdx.containerSecurityContext` |
| Recursos razonables | perfiles `small/medium/large` (`cdx.resources`) |
| Probes de readiness/liveness (y startup opcional) | `cdx.podSpec` |
| Identidad propia (ServiceAccount, sin token montado) | `cdx.serviceAccount` |
| Secretos desde Vault con convención de rutas | `cdx.externalSecrets` |
| Exposición por el Gateway compartido | `cdx.httpRoute` |
| Alta disponibilidad (PDB, HPA, topologySpread) | opcional por values |
| Despliegue sin caída | `maxUnavailable: 0` |

## Versionado del estándar

- Cada chart tiene versión semántica (`Chart.yaml`).
- En `main`, la CI publica una etiqueta git `<chart>-v<versión>` cuando hay una versión nueva.
- Cada servicio elige en `app.yaml` → `chartRevision`:
  - `main` en dev (siempre el último estándar),
  - `web-service-v0.3.0` en pre y pro (fijado, se sube a propósito).
- Cambio incompatible → versión mayor + nota de migración + periodo de convivencia.

> **Evolución en producción:** publicar los charts como artefactos OCI (Harbor, Quay,
> Nexus) con `helm push` en lugar de etiquetas git, y consumirlos desde Argo CD como
> repositorio Helm OCI. El modelo de versionado es el mismo.

## Probar los charts

```bash
./scripts/build-chart-deps.sh
helm lint charts/golden-paths/web-service -f charts/golden-paths/web-service/ci/test-values.yaml
helm plugin install https://github.com/helm-unittest/helm-unittest
helm unittest charts/golden-paths/web-service
./scripts/render.sh dev demo-app
```

## Ejercicios para aprender

1. Añade `topologySpread: true` en pro y mira el resultado con `./scripts/render.sh pro demo-app`.
2. Crea un perfil `xlarge` en `cdx-common`, sube la versión de las librerías y de los
   golden paths, reconstruye dependencias y añade un test unitario que lo compruebe.
3. Añade a `cdx-workloads` un `ServiceMonitor` opcional (`metrics.enabled`) y úsalo en web-service.
4. Rompe el contrato a propósito (`size: huge`, `image.tag: latest`) y mira qué falla y dónde.
