# CDX Platform · GitOps Laboratory

Repositorio de referencia para construir una plataforma DevOps con **Git como única fuente de verdad**, **Argo CD como motor de entrega continua** y **Jenkins como motor de integración continua**.

Incluye la infraestructura declarativa de una plataforma Kubernetes completa, sus aplicaciones de ejemplo, los estándares Helm y Jenkins, la documentación de arquitectura y un laboratorio práctico de seguridad y preparación CKS.

> [!NOTE]
> Este monorepo conserva tres niveles de evolución del laboratorio. La implementación más completa y reciente está en [`v3/cdx-gitops/`](v3/cdx-gitops/). Las carpetas raíz representan una versión inicial y `v2/` mantiene la plataforma anterior para consulta o ejercicios reproducibles.

## Propósito

La plataforma separa responsabilidades:

- Los equipos desarrollan su aplicación y su `Jenkinsfile`.
- Jenkins valida el código y construye artefactos mediante una shared library reutilizable.
- Este repositorio declara la configuración de plataforma, los servicios, sus entornos y las versiones desplegadas.
- Argo CD observa Git y reconcilia el clúster con el estado declarado.
- Vault y External Secrets Operator suministran secretos sin almacenarlos en Git.
- Kyverno, Pod Security Admission y las políticas de red aplican estándares de seguridad.

El flujo recomendado sigue el principio **build once, deploy many**: se construye una imagen una vez, se identifica de forma inmutable y se promociona la misma imagen entre entornos.

```mermaid
flowchart LR
    DEV["Código de servicio"] --> CI["Jenkins CI"]
    LIB["jenkins-shared-library"] --> CI
    CI -->|"imagen, SBOM y firma"| REG["Registro de imágenes"]
    CI -->|"commit de versión/digest"| GIT["Repositorio GitOps"]
    GIT --> ARGO["Argo CD"]
    ARGO -->|"reconciliación"| PLATFORM["Plataforma compartida"]
    ARGO -->|"reconciliación"| APPS["Servicios por entorno"]
```

## Versiones incluidas

| Versión | Ubicación | Contenido |
|---|---|---|
| Base | [`./`](./) | Ejemplo inicial con charts, entornos, bootstrap y recursos de Argo CD |
| v2 | [`v2/`](v2/) | Plataforma completa con dos árboles App of Apps, Vault, ESO, Istio, Gateway API, Kyverno, Jenkins y golden paths |
| v3 · actual | [`v3/`](v3/) | v2 más promoción por PR, cadena de suministro firmada, seguridad reforzada, Falco opcional y prácticas CKS |

Para empezar una nueva instalación o un laboratorio completo, utiliza la versión v3:

```bash
cd v3/cdx-gitops
```

## Arquitectura de la plataforma v3

El despliegue se organiza en dos árboles independientes de App of Apps:

| Árbol | Responsable | Contenido |
|---|---|---|
| Plataforma | Equipo de plataforma | Argo CD, Istio, Gateway API, Vault, ESO, Kyverno, Jenkins y rutas comunes |
| Workloads | Equipos de producto | ApplicationSet de servicios, AppProjects y namespaces por equipo/entorno |

Además, el repositorio separa:

- [`platform/`](v3/cdx-gitops/platform/) para aplicaciones y configuraciones compartidas.
- [`workloads/`](v3/cdx-gitops/workloads/) para el catálogo dinámico de cargas de negocio.
- [`envs/`](v3/cdx-gitops/envs/) para la configuración de cada servicio y entorno.
- [`charts/`](v3/cdx-gitops/charts/) para los library charts y los golden paths Helm.
- [`bootstrap/`](v3/cdx-gitops/bootstrap/) para los pasos manuales mínimos necesarios al crear el entorno.
- [`scripts/`](v3/cdx-gitops/scripts/) para validación, renderizado, versiones y promociones.
- [`docs/`](v3/cdx-gitops/docs/) para guías, arquitectura, ADR y runbooks.
- [`security/`](v3/cdx-gitops/security/) para hardening, CKS y controles de seguridad.

## Tecnologías principales

| Área | Tecnología |
|---|---|
| Clúster local | Docker, kind, Kubernetes |
| Entrega continua | Argo CD, Kustomize/Helm |
| Integración continua | Jenkins, Shared Libraries Groovy |
| Empaquetado | Helm library charts y golden paths |
| Gestión de secretos | HashiCorp Vault, External Secrets Operator |
| Entrada y tráfico | Gateway API, Istio ambient |
| Política y admisión | Kyverno, Pod Security Admission |
| Seguridad de imágenes | Trivy, SBOM, cosign |
| Seguridad en ejecución | NetworkPolicy, seccomp, AppArmor, Falco |
| Validación | yamllint, Helm lint, helm-unittest, chart-testing, kubeconform, Trivy |

## Contenido del monorepo

```text
cdx-gitops/
├── argocd/                       # Ejemplo inicial de Application y AppProject
├── bootstrap/                    # Bootstrap inicial
├── charts/                       # Charts iniciales
├── envs/                         # Valores iniciales por entorno
├── v2/
│   ├── cdx-gitops/               # Plataforma y documentación v2
│   ├── demo-app/                 # Aplicación de ejemplo
│   ├── jenkins-shared-library/   # Shared library Jenkins v2
│   └── LAB-v2.md                 # Guía del laboratorio v2
├── v3/
│   ├── cdx-gitops/               # Plataforma y documentación v3
│   ├── demo-app/                 # Aplicación de ejemplo
│   ├── jenkins-shared-library/   # Shared library Jenkins v3
│   ├── LAB-v2.md                 # Guía general de plataforma
│   └── LAB-SEC.md                # Laboratorio de seguridad y CKS
└── README.md
```

## Cómo funciona la entrega

1. Un cambio aprobado entra en `main` del repositorio de una aplicación.
2. Jenkins ejecuta tests y controles de seguridad.
3. Jenkins genera una imagen e identifica su digest.
4. Jenkins crea el SBOM, firma la imagen y publica un resultado verificable.
5. Jenkins actualiza el catálogo `envs/dev/<servicio>/values.yaml`.
6. Argo CD sincroniza automáticamente el servicio en `dev`.
7. Una Pull Request promociona la misma imagen a `pre`.
8. Después de la aprobación, una etiqueta de release promociona esa imagen a `pro`.
9. La sincronización de `pro` se mantiene manual, como medida de control.

Los detalles de promoción están documentados en [Promoción entre entornos](v3/cdx-gitops/docs/12-promocion-entre-entornos.md).

## Arranque rápido de la versión v3

### Requisitos

- Docker
- `kind`
- `kubectl`
- Helm 3
- `yq` de mikefarah, versión 4
- `jq`
- CLI de Argo CD
- Jenkins, GitHub y Vault solo son necesarios para el flujo CI/CD completo

La plataforma completa necesita aproximadamente 10–12 GB de RAM. Para reducir consumo, revisa [LAB-v2.md](v3/LAB-v2.md).

### Preparación

```bash
cd v3/cdx-gitops

# Sustituye el marcador por el propietario real de los repositorios
grep -rl CHANGE_ME . | xargs sed -i 's/CHANGE_ME/<tu-usuario>/g'

# Construye las dependencias de los charts
./scripts/pin-chart-versions.sh
./scripts/build-chart-deps.sh
```

Las versiones fijadas y las dependencias deben validarse y confirmarse antes del bootstrap.

### Bootstrap local

```bash
./bootstrap/00-kind-cluster.sh
./bootstrap/01-argocd.sh
./bootstrap/02-root.sh

# Vault permanece sellado inicialmente; init/unseal continúa el arranque
./bootstrap/03-vault-init.sh
./bootstrap/04-vault-configure.sh
```

Estos scripts son deliberadamente manuales para la parte que no puede resolverse mediante GitOps: creación del clúster, instalación inicial de Argo CD, registro de la raíz e inicialización de Vault.

La guía completa está en [Bootstrap](v3/cdx-gitops/docs/02-bootstrap.md).

## Operaciones y validación

Desde `v3/cdx-gitops/`:

```bash
# Construir dependencias de charts
./scripts/build-chart-deps.sh

# Renderizar un servicio concreto
./scripts/render.sh dev demo-app

# Renderizar todos los servicios
./scripts/render-all.sh rendered

# Lint y test del golden path web-service
helm lint charts/golden-paths/web-service \
  -f charts/golden-paths/web-service/ci/test-values.yaml
helm unittest charts/golden-paths/web-service

# Validar el estado en YAML
yamllint -c .yamllint .

# Comprobar las políticas de promoción
./scripts/check-promotion-order.sh origin/main
```

La CI equivalente también se ejecuta mediante:

- `.github/workflows/ci.yaml` en GitHub Actions.
- `ci/Jenkinsfile` como pipeline Jenkins.

## Seguridad

La plataforma aplica controles en varias capas:

- Secretos gestionados por Vault y External Secrets Operator.
- Namespaces de servicios con Pod Security Admission `restricted`.
- Políticas Kyverno para recursos, registros, usuarios no-root y versiones de imágenes.
- NetworkPolicies de denegación por defecto y acceso DNS explícito.
- Istio ambient para mTLS entre servicios.
- SBOM, escaneos Trivy y firma/verificación con cosign.
- Controles opcionales de seccomp, AppArmor, Falco y RuntimeClass.
- Clúster `kind-cks` desechable para prácticas de hardening y simulacros CKS.

Punto de entrada recomendado: [Laboratorio de seguridad](v3/cdx-gitops/security/README.md) y [guía de seguridad](v3/cdx-gitops/docs/13-seguridad.md).

## Documentación

La documentación principal está organizada en:

- [Arquitectura](v3/cdx-gitops/docs/01-arquitectura.md)
- [Bootstrap](v3/cdx-gitops/docs/02-bootstrap.md)
- [App of Apps](v3/cdx-gitops/docs/03-app-of-apps.md)
- [Golden paths Helm](v3/cdx-gitops/docs/04-golden-paths-helm.md)
- [Vault y External Secrets](v3/cdx-gitops/docs/05-secretos-vault-eso.md)
- [Gateway API e Istio](v3/cdx-gitops/docs/06-networking-gateway-api-istio.md)
- [CI con Jenkins](v3/cdx-gitops/docs/07-ci-jenkins.md)
- [Estándares](v3/cdx-gitops/docs/08-estandares.md)
- [Onboarding de servicios](v3/cdx-gitops/docs/09-onboarding-servicio.md)
- [Runbooks](v3/cdx-gitops/docs/10-runbooks.md)
- [Preguntas de entrevista](v3/cdx-gitops/docs/11-preguntas-entrevista.md)
- [Promoción entre entornos](v3/cdx-gitops/docs/12-promocion-entre-entornos.md)
- [Seguridad](v3/cdx-gitops/docs/13-seguridad.md)
- [ADR](v3/cdx-gitops/docs/adr/)
- [Glosario](v3/cdx-gitops/docs/glosario.md)

## Convenciones

- Git es el repositorio de configuración y el estado deseado.
- Argo CD administra el despliegue; Jenkins no aplica manifiestos directamente.
- Los entornos son `dev`, `pre` y `pro`.
- Dev y pre usan sincronización automática; pro requiere sincronización manual.
- Los secretos no se incluyen en Git.
- Los charts usan perfiles de recursos y valores validados.
- Las aplicaciones se dan de alta siguiendo el catálogo `envs/<entorno>/<servicio>/`.
- Los cambios estructurales deben registrarse como ADR.
- `CHANGE_ME` indica marcadores que deben personalizarse antes del despliegue.

## Guías de laboratorio

- [`v2/LAB-v2.md`](v2/LAB-v2.md): montaje completo de la plataforma v2.
- [`v3/LAB-v2.md`](v3/LAB-v2.md): evolución y puesta en marcha de la plataforma v3.
- [`v3/LAB-SEC.md`](v3/LAB-SEC.md): plan de seguridad, cadena de suministro y CKS.