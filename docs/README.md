# Documentación de la plataforma CDX

> **Para qué sirve esta carpeta.** Explica *qué* hay en la plataforma, *por qué* está
> diseñada así y *cómo* se opera. Está escrita para dos lectores: un ingeniero que se
> incorpora al equipo y yo mismo dentro de seis meses.

## Por dónde empezar

| Si quieres… | Lee |
|---|---|
| Entender la plataforma de un vistazo | [01 · Arquitectura](01-arquitectura.md) |
| Levantarla desde cero | [02 · Bootstrap](02-bootstrap.md) |
| Saber cómo se despliega todo con Argo CD | [03 · App of Apps](03-app-of-apps.md) |
| Entender los charts y los golden paths | [04 · Golden paths con Helm](04-golden-paths-helm.md) |
| Gestionar secretos | [05 · Secretos: Vault + ESO](05-secretos-vault-eso.md) |
| Exponer servicios y entender el mesh | [06 · Networking: Gateway API + Istio ambient](06-networking-gateway-api-istio.md) |
| Diseñar pipelines | [07 · CI con Jenkins](07-ci-jenkins.md) |
| Conocer las reglas del juego | [08 · Estándares](08-estandares.md) |
| Dar de alta un servicio nuevo | [09 · Onboarding de un servicio](09-onboarding-servicio.md) |
| Resolver un problema | [10 · Runbooks](10-runbooks.md) |
| Preparar una entrevista sobre todo esto | [11 · Preguntas y respuestas](11-preguntas-entrevista.md) |
| Entender cómo se promociona de dev a pre y pro | [12 · Promoción entre entornos](12-promocion-entre-entornos.md) |
| Conocer los controles de seguridad | [13 · Seguridad](13-seguridad.md) · laboratorio en [`security/`](../security/) |
| Saber por qué se tomó una decisión | [adr/](adr/) · [Glosario](glosario.md) |

## Decisiones de arquitectura (ADR)

| ADR | Decisión |
|---|---|
| [0001](adr/0001-gitops-con-argocd.md) | GitOps con Argo CD como único mecanismo de despliegue |
| [0002](adr/0002-app-of-apps-dos-arboles.md) | App of Apps con dos árboles: plataforma y negocio |
| [0003](adr/0003-monorepo-de-configuracion.md) | Monorepo de configuración con catálogo de servicios |
| [0004](adr/0004-golden-paths-con-library-charts.md) | Golden paths con library charts de Helm |
| [0005](adr/0005-vault-y-external-secrets.md) | Vault + External Secrets Operator para secretos |
| [0006](adr/0006-gateway-api.md) | Gateway API en lugar de Ingress |
| [0007](adr/0007-istio-ambient.md) | Istio en modo ambient como service mesh e implementación de Gateway API |
| [0008](adr/0008-jenkins-solo-ci-shared-library.md) | Jenkins solo para CI, con shared library; Argo CD para CD |
| [0009](adr/0009-trunk-based-development.md) | Trunk-based development y versionado |
| [0010](adr/0010-kyverno-politicas.md) | Kyverno para políticas de admisión |
| [0011](adr/0011-perfiles-de-recursos.md) | Perfiles de recursos (t-shirt sizing) |
| [0012](adr/0012-sincronizacion-por-entorno.md) | Sincronización automática en dev/pre, manual en pro |
| [0013](adr/0013-promocion-por-pull-request.md) | Promoción por Pull Request con imagen inmutable |
| [0014](adr/0014-cadena-de-suministro-firmada.md) | Cadena de suministro firmada (SBOM + cosign + verificación) |
| [0015](adr/0015-pod-security-restricted.md) | Pod Security Admission restricted + Kyverno |

Plantilla para nuevas decisiones: [adr/0000-plantilla.md](adr/0000-plantilla.md).
