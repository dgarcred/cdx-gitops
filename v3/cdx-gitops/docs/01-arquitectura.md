# 01 · Arquitectura

## La idea en una frase

**Git es la única fuente de verdad.** Los desarrolladores entregan código; la plataforma
lo convierte en imágenes verificadas (Jenkins), describe dónde y cómo deben ejecutarse
(este repositorio) y Argo CD hace que el clúster coincida con lo descrito.

## Capas

```mermaid
flowchart TB
  subgraph Dev["Equipos de desarrollo"]
    code["Repo del servicio<br/>código + Dockerfile + Jenkinsfile (2 líneas)"]
  end

  subgraph CI["CI · Jenkins (solo construye y valida)"]
    lib["Shared library cdx-lib<br/>golden paths de CI"]
    build["build → tests → imagen → escaneo"]
  end

  subgraph Git["cdx-gitops (este repo)"]
    catalog["envs/&lt;entorno&gt;/&lt;servicio&gt;<br/>app.yaml + values.yaml"]
    charts["charts/golden-paths<br/>+ libs"]
    platform["platform/<br/>herramientas"]
  end

  subgraph Cluster["Clúster Kubernetes"]
    argo["Argo CD"]
    tools["Istio · Gateway · Kyverno · Vault · ESO · Jenkins"]
    apps["Servicios de negocio"]
  end

  code --> build
  lib --> build
  build -- "commit de la nueva versión" --> catalog
  argo -- "observa" --> Git
  argo -- "reconcilia" --> tools
  argo -- "reconcilia" --> apps
```

| Capa | Responsable | Qué contiene |
|---|---|---|
| **Bootstrap** | Plataforma (a mano, una vez) | Clúster, Argo CD inicial, raíz, init de Vault |
| **Plataforma** (`platform/`) | Plataforma | Herramientas compartidas, sus values y su configuración |
| **Estándar** (`charts/`, `cdx-lib`) | Plataforma | Golden paths de despliegue (Helm) y de CI (Jenkins) |
| **Catálogo** (`envs/`) | Equipos (con revisión) | Qué servicios existen, en qué versión y con qué configuración |
| **Código** (repos de servicios) | Equipos | Aplicación, Dockerfile, Jenkinsfile |

## Flujo de un cambio de código hasta producción

1. El desarrollador hace merge a `main` de su servicio.
2. Jenkins (golden path `javaServicePipeline`): secretos, tests, análisis → imagen `1.0.42-3f9c2ab` → escaneo Trivy → SBOM → firma cosign.
3. Jenkins hace commit en `envs/dev/<servicio>/values.yaml` con la nueva etiqueta y su **digest**.
4. Argo CD detecta el cambio y despliega en **dev** (sincronización automática).
5. Jenkins abre (o actualiza) la **PR `promote/<servicio>-pre`**. La revisión de la PR *es* la aprobación del cambio; al hacer merge, Argo CD despliega en **pre**.
6. Para **pro**: una etiqueta `vX.Y.Z` en el servicio reetiqueta la misma imagen (sin recompilar), verifica su firma y abre la **PR `promote/<servicio>-pro`**. Tras el merge, **sincronización manual** en Argo CD dentro de la ventana de cambios. Detalle en [12 · Promoción](12-promocion-entre-entornos.md).

> **Build once, deploy many:** la imagen se construye una vez. Entre entornos solo se
> promociona la *misma* etiqueta; nunca se recompila.

## Principios

1. **Todo es código** (despliegues, configuración de herramientas, políticas, pipelines, jobs de Jenkins).
2. **Lo mínimo a mano**, y lo que se hace a mano está documentado ([02-bootstrap](02-bootstrap.md)).
3. **La ruta recomendada es la más cómoda**: si el golden path es lo más fácil, se adopta solo.
4. **Seguro por defecto**: sin root, sin `latest`, sin secretos en Git, mTLS entre servicios.
5. **Controles automáticos, no revisiones manuales**: Kyverno, quality gates, CI del repo GitOps.
6. **Separación de responsabilidades**: CI construye, CD despliega; plataforma define el estándar, los equipos lo usan.

## Mapa de namespaces

| Namespace | Qué hay |
|---|---|
| `argocd` | Argo CD |
| `istio-system` | istiod, istio-cni, ztunnel |
| `istio-ingress` | Gateway `cdx-gateway` y rutas de herramientas |
| `kyverno` | Kyverno |
| `vault` | Vault |
| `external-secrets` | External Secrets Operator |
| `jenkins` | Jenkins y sus agentes efímeros |
| `<equipo>-<entorno>` | Servicios de negocio (p. ej. `payments-dev`), en el mesh (ambient) |
