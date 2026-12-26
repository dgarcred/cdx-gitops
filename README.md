# cdx-gitops

[![ci](https://github.com/dgarcred/cdx-gitops/actions/workflows/ci.yaml/badge.svg?branch=main)](https://github.com/dgarcred/cdx-gitops/actions/workflows/ci.yaml)

Repositorio GitOps de **CDX**, un laboratorio que reproduce la plataforma de un Centro de Excelencia DevOps sobre Kubernetes. Todo lo que corre en el clúster se declara aquí y lo despliega **Argo CD**: tanto las herramientas de plataforma como los servicios de negocio.

> Es un proyecto de aprendizaje que se ejecuta en local con kind. Donde el laboratorio simplifica algo respecto a producción, la documentación lo indica.

## Qué incluye

- **GitOps completo**: patrón *App of Apps* con dos árboles, plataforma y negocio. Argo CD se gestiona también a sí mismo.
- **Golden paths con Helm**: tres charts (`web-service`, `worker`, `cronjob`) sobre dos library charts. Un servicio declara solo lo que lo diferencia.
- **Secretos fuera de Git**: Vault y External Secrets Operator.
- **Red**: Gateway API para la entrada e Istio en modo ambient para el mTLS entre servicios.
- **Seguridad por capas**: Pod Security `restricted`, políticas de Kyverno, y gitleaks y Trivy en la CI.
- **Promoción por Pull Request**: dev → pre → pro, con una comprobación en la CI que impide saltarse un entorno.

## Cómo funciona

```mermaid
flowchart LR
  subgraph repo["cdx-gitops (main)"]
    apps["platform/apps"]
    envs["envs/&lt;entorno&gt;/&lt;servicio&gt;"]
    charts["charts/golden-paths"]
  end
  subgraph cluster["Clúster Kubernetes"]
    argo["Argo CD"]
    tools["Istio · Gateway · Kyverno<br/>Vault · ESO · Jenkins"]
    svc["Servicios<br/>dev · pre · pro"]
  end
  apps --> argo
  envs --> argo
  charts --> argo
  argo --> tools
  argo --> svc
```

Un cambio en `main` se despliega solo en la plataforma, en dev y en pre. En pro, la sincronización es manual. El diseño completo está en [Arquitectura](docs/01-arquitectura.md).

## Estructura

| Carpeta | Contenido |
|---|---|
| [`bootstrap/`](bootstrap/) | Lo único que se ejecuta a mano: clúster, Argo CD, aplicación raíz y Vault |
| [`platform/`](platform/) | Herramientas de plataforma: Applications, values y manifiestos |
| [`workloads/`](workloads/) | AppProjects por equipo y ApplicationSet de servicios |
| [`envs/`](envs/) | Catálogo: `app.yaml` y `values.yaml` por servicio y entorno |
| [`charts/`](charts/) | Library charts y golden paths |
| [`security/`](security/) | Laboratorio de seguridad y preparación del CKS |
| [`examples/`](examples/) | Ejemplos de Gateway API, Istio y Vault |
| [`scripts/`](scripts/) | Renderizado, dependencias, versiones y orden de promoción |
| [`ci/`](ci/), [`.github/`](.github/) | La CI, en Jenkins y en GitHub Actions |
| [`docs/`](docs/) | Guías, estándares, runbooks y decisiones de arquitectura (ADR) |

## Puesta en marcha

**Requisitos:** `docker`, `kind`, `kubectl`, `helm`, `jq`, la CLI `argocd` y `yq` v4 ([mikefarah](https://github.com/mikefarah/yq), no el de Python).

Argo CD lee la configuración desde GitHub, así que necesitas tu propio fork:

1. Haz un fork, clónalo y sustituye el usuario de GitHub:

   ```bash
   git grep -l dgarcred -- .github bootstrap platform workloads \
     | xargs sed -i 's/dgarcred/<tu-usuario>/g'
   ```

2. Haz commit y push a `main`.
3. Crea el clúster e instala la plataforma:

   ```bash
   ./bootstrap/00-kind-cluster.sh
   ./bootstrap/01-argocd.sh
   ./bootstrap/02-root.sh
   ./bootstrap/03-vault-init.sh
   ./bootstrap/04-vault-configure.sh
   ```

La sincronización se detiene en Vault hasta ejecutar `03-vault-init.sh`; es lo esperado. La [guía de bootstrap](docs/02-bootstrap.md) explica cada paso y qué observar.

Los pipelines de Jenkins dependen de una shared library (`cdx-lib`) y del código de `demo-app`, que están en repositorios aparte y no son públicos. El resto de la plataforma no los necesita.

## Uso habitual

| Tarea | Cómo |
|---|---|
| Ver los manifiestos de un servicio | `./scripts/render.sh dev demo-app` |
| Renderizar todo el catálogo | `./scripts/render-all.sh` |
| Reconstruir dependencias tras cambiar `charts/libs/` | `./scripts/build-chart-deps.sh` |
| Validar en local, como en la CI | `.claude/skills/validar/scripts/validar.sh` |
| Dar de alta un servicio | [Guía de onboarding](docs/09-onboarding-servicio.md) |
| Promocionar una versión | [Guía de promoción](docs/12-promocion-entre-entornos.md) |
| Resolver un problema | [Runbooks](docs/10-runbooks.md) |

La validación local omite, y lo indica, las herramientas que no estén instaladas.

## Documentación

El [índice de la documentación](docs/README.md) propone por dónde empezar según lo que busques. Destacan los [estándares](docs/08-estandares.md), con el control que hace cumplir cada uno, y los [ADR](docs/adr/), con el porqué de cada decisión.

## Desarrollo asistido con IA

En este proyecto se usa [Claude Code](https://claude.com/claude-code) como asistente para escribir código, documentación y revisiones. Sus cambios pasan por la misma CI que cualquier otro, y la responsabilidad de lo que se integra es del autor.

La configuración está versionada y se puede reutilizar:

| Fichero | Función |
|---|---|
| [`CLAUDE.md`](CLAUDE.md) | Contexto general del repositorio |
| [`.claude/rules/`](.claude/rules/) | Normas que se cargan según la carpeta en la que se trabaja |
| [`.claude/skills/`](.claude/skills/) | Procedimientos: `/validar` y `/nuevo-servicio` |
| [`.claude/agents/`](.claude/agents/) | Agente que revisa el impacto de un cambio |
| [`.claude/settings.json`](.claude/settings.json) | Permisos y validación automática tras cada edición |

## Autor

[@dgarcred](https://github.com/dgarcred)
