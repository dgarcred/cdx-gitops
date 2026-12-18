# 07 · CI con Jenkins

> Esta guía es larga a propósito: es la referencia para diseñar pipelines profesionales.
> Ejemplos ejecutables en el repo `jenkins-shared-library` (`vars/` y `examples/`).

## 1. El papel de Jenkins en la plataforma

**Jenkins hace CI, no CD.** Construye, prueba, analiza, publica imágenes y, como último
paso, **cambia una versión en Git**. Nunca ejecuta `kubectl` ni `helm upgrade` contra los
clústeres: eso lo hace Argo CD.

| Ventaja de separar CI y CD | Por qué importa |
|---|---|
| Jenkins no tiene credenciales de los clústeres | Un Jenkins comprometido no puede tocar producción |
| Todo despliegue es un commit | Auditoría, revisión y rollback (`git revert`) gratis |
| Argo CD detecta y corrige el drift | El clúster no se desvía de lo declarado |
| Cada herramienta hace lo que mejor sabe | Jenkins: orquestar builds. Argo CD: reconciliar estado |

## 2. Arquitectura de Jenkins en Kubernetes

```text
┌──────────────── namespace jenkins ────────────────┐
│  Controlador (StatefulSet, PVC)                   │
│   · numExecutors: 0 → NO ejecuta builds           │
│   · JCasC: configuración desde Git                │
│   · Job DSL: jobs desde Git                       │
│                                                   │
│  Agentes efímeros (un pod por build)              │
│   ┌──────────── pod ────────────┐                 │
│   │ jnlp │ maven │ buildkit │ … │ ← workspace     │
│   └─────────────────────────────┘    compartido   │
└───────────────────────────────────────────────────┘
```

- **Controlador sin ejecutores:** un build malicioso o pesado nunca corre junto a las
  credenciales y la configuración del controlador.
- **Agentes efímeros (plugin Kubernetes):** cada build arranca un pod limpio con las
  herramientas exactas que necesita (definidas en `resources/podTemplates/*.yaml`) y se
  destruye al terminar. Sin "agentes mascota" llenos de basura y versiones mezcladas.
- **Un contenedor por herramienta:** `container('maven') { sh '...' }`. Todos comparten el
  workspace.

## 3. Jenkins 100 % como código

| Qué | Dónde se define | Herramienta |
|---|---|---|
| Instalación y plugins | `platform/values/jenkins.yaml` | Chart de Helm + Argo CD |
| Configuración del sistema | mismo fichero, bloque `JCasC` | Configuration as Code |
| Credenciales | Vault → ESO → Secret → JCasC `${secreto-clave}` | ESO + JCasC |
| Jobs | bloque `04-jobs` (Job DSL) | Job DSL |
| Lógica de los pipelines | repo `jenkins-shared-library` | Shared library |
| Pipeline de cada servicio | `Jenkinsfile` en su repo (2 líneas) | Pipeline |

**Consecuencia:** si se pierde el controlador, se reconstruye desde Git. Lo único que se
pierde es el histórico de builds (en el PVC; para conservarlo, backup del PVC).

> **Regla de oro:** nadie configura Jenkins desde la interfaz. Si alguien lo hace, el
> siguiente despliegue lo sobrescribe. El mensaje del sistema lo recuerda.

## 4. Tipos de job: cuál usar

| Tipo | Qué es | Cuándo |
|---|---|---|
| Freestyle | Configuración por formularios | **Nunca** en una plataforma moderna (no versionable) |
| Pipeline | Un `Jenkinsfile` para un job | Jobs puntuales: promociones, mantenimiento (p. ej. `platform/promote`) |
| **Multibranch Pipeline** | Un job por rama/PR/tag de un repo, detectados automáticamente | **Lo estándar** para cada repositorio de código |
| Organization Folder | Escanea una organización de GitHub/GitLab y crea un Multibranch por repo con Jenkinsfile | Cuando hay decenas de repos: alta automática de servicios |

## 5. Anatomía de un pipeline declarativo

Referencia completa y comentada: `jenkins-shared-library/examples/anatomy/Jenkinsfile`.

| Directiva | Para qué | Ejemplo |
|---|---|---|
| `agent` | Dónde se ejecuta (global o por stage) | `kubernetes { yaml ... }`, `none` |
| `options` | Comportamiento del job | `timeout`, `buildDiscarder`, `disableConcurrentBuilds`, `timestamps` |
| `parameters` | Entradas del usuario | `string`, `choice`, `booleanParam` |
| `triggers` | Ejecución automática | `cron('H 2 * * *')`, `pollSCM` |
| `environment` | Variables (y credenciales con `credentials()`) | `GH = credentials('github-pat')` |
| `stages` / `stage` / `steps` | Estructura y pasos | `sh`, `echo`, `junit`, `archiveArtifacts` |
| `when` | Condición de un stage | `branch 'main'`, `buildingTag()`, `changeRequest()`, `expression {}` |
| `parallel` | Stages concurrentes | lint + tests + audit a la vez |
| `matrix` | Combinaciones de ejes | Java 17/21 × Postgres/Oracle |
| `input` | Aprobación manual | promoción a producción |
| `script` | Groovy imperativo dentro del declarativo | bucles, capturar salida de `sh` |
| `post` | Acciones según el resultado | `always`, `success`, `failure`, `unstable`, `fixed`, `cleanup` |

Detalles que distinguen a alguien con experiencia:

- **`H` en cron** (`H 2 * * *`): reparte la carga para que no arranquen todos los jobs a la vez.
- **`beforeAgent true`** en `when`: evalúa la condición antes de pedir un pod.
- **`agent none` + agent por stage** cuando hay `input`: esperar una aprobación no debe
  tener un pod reservado durante horas (ver `examples/terraform`).
- **Credenciales con comillas simples en `sh`** (`sh 'curl -u $USER:$PASS'`): las expande el
  shell, no Groovy, y no se filtran a los logs ni a los ficheros de la build.
- **`returnStdout` / `returnStatus`** en `sh` para capturar resultado sin romper el build.
- **`unstable()`** en lugar de `error()` cuando algo es un aviso y no un bloqueo.
- **`stash`/`unstash`** para pasar ficheros entre stages que corren en agentes distintos.

### Declarativo vs scripted

| | Declarativo | Scripted |
|---|---|---|
| Sintaxis | Estructura fija (`pipeline { ... }`) | Groovy libre (`node { ... }`) |
| Validación | Antes de ejecutar | En tiempo de ejecución |
| Legibilidad para equipos | Alta | Baja |
| Uso recomendado | **Jenkinsfiles** | Dentro de la shared library y de bloques `script {}` |

Ejemplo comparativo: `examples/scripted/Jenkinsfile`.

## 6. Shared libraries: el corazón de la estandarización

```text
jenkins-shared-library/
├── vars/        ← funciones globales que usan los Jenkinsfile (javaServicePipeline, buildImage…)
├── src/         ← clases Groovy (com/cdx/pipeline/Defaults.groovy): lógica testeable
└── resources/   ← ficheros que se leen con libraryResource() (podTemplates/*.yaml)
```

Dos niveles en `vars/`:

| Nivel | Ejemplos | Para qué |
|---|---|---|
| **Plantillas** (pipeline completo) | `javaServicePipeline`, `frontendPipeline`, `chartPipeline` | El golden path de CI de cada tipo de software |
| **Pasos** (bloques reutilizables) | `buildImage`, `scanImage`, `gitopsUpdate`, `imageTag` | Componer pipelines propios sin reinventar |

Un equipo con un caso especial puede escribir su Jenkinsfile declarativo **usando los
pasos** (sin salirse del estándar de construcción, escaneo y despliegue).

**Configuración global** (JCasC, `globalLibraries`): disponible para todos los jobs,
*trusted* (no pasa por el sandbox de Groovy). También existen librerías a nivel de carpeta.

**Versionado:**

```groovy
@Library('cdx-lib') _            // rama por defecto (main)
@Library('cdx-lib@v2.1.0') _     // versión fijada (recomendado para servicios críticos)
@Library('cdx-lib@feature/x') _  // probar un cambio de la librería en un servicio
```

Reglas: SemVer con etiquetas git, CHANGELOG, cambios incompatibles solo en versión mayor
con periodo de convivencia. Tests de la librería con **JenkinsPipelineUnit**.

**Configuración por convención:** `Defaults.merge(cfg)` combina los valores por defecto de
la plataforma con los del servicio. El Jenkinsfile solo declara lo que es distinto.

## 7. Diseñar pipelines según el caso de negocio

### Principios que aplican siempre

1. **Feedback rápido:** lo barato y lo que más falla, primero (compilar, tests unitarios, lint). Paraleliza lo independiente.
2. **Fail fast:** un quality gate roto para el pipeline; nada defectuoso sigue adelante.
3. **Build once, deploy many:** una imagen por commit; entre entornos se promociona la misma etiqueta.
4. **Artefactos inmutables y trazables:** `1.0.42-3f9c2ab` (versión + build + commit), nunca `latest`.
5. **Seguridad integrada:** SAST (Sonar), dependencias (`npm audit`, OWASP), imagen (Trivy), secretos fuera del código.
6. **Entornos efímeros y reproducibles:** agentes en contenedores con versiones fijadas.
7. **Idempotencia:** relanzar un pipeline no debe romper nada (p. ej. `gitopsUpdate` no hace commit si no hay cambios).
8. **CI ≠ CD:** el pipeline termina en Git; Argo CD despliega.
9. **Lo distinto según la rama:** PR = validar; main = publicar en dev; tag = release.

### Catálogo de casos

| Caso | Pipeline | Flujo y decisiones clave |
|---|---|---|
| Microservicio Java | `javaServicePipeline` | PR: secretos, build+tests, Dockerfile, dependencias · main: imagen → Trivy → SBOM → firma → commit en dev → PR a pre · tag `vX.Y.Z`: retag sin recompilar → verificar firma → PR a pro (ver [12](12-promocion-entre-entornos.md)) |
| Frontend Angular | `frontendPipeline` | `npm ci` → lint + tests + audit **en paralelo** → build → imagen nginx sin root → GitOps |
| Librería compartida | `mavenLibraryPipeline` | No se despliega: SNAPSHOT en main, versión inmutable en tag (Nexus). Los consumidores fijan versión |
| Repositorio GitOps / charts | `chartPipeline` | yamllint → deps → ct lint → helm-unittest → render → kubeconform → Kyverno CLI → etiquetar golden paths |
| Promoción entre entornos | `promotePipeline` | Parámetros, validación del orden dev→pre→pro, misma imagen, `input` para pro, PR |
| Infraestructura (Terraform) | `examples/terraform` | plan en PR (artefacto revisable) → input → apply del **mismo** plan; sin concurrencia |
| Escaneo nocturno | `examples/nightly-security-scan` | `cron`, parallel dinámico, `unstable` en vez de fallo, notificación |
| Compatibilidad multi-versión | `examples/matrix` | `matrix` de ejes (Java 17/21) con agente por celda |
| Hotfix en producción | Rama `hotfix/*` desde la etiqueta de pro → mismo pipeline → etiqueta `vX.Y.Z+1` → PR directa a pre/pro con aprobación |
| Microservicios en monorepo | `when { changeset 'services/x/**' }` o un job por carpeta: construir solo lo que cambió |

### Cómo razonar un pipeline nuevo en una entrevista

1. **¿Qué se entrega?** (imagen, librería, infraestructura, configuración)
2. **¿Qué tiene que ser cierto para entregarlo?** → quality gates (tests, cobertura, vulnerabilidades, políticas)
3. **¿Cuándo se ejecuta y qué hace en cada caso?** → PR / main / tag / cron / manual
4. **¿Dónde se ejecuta?** → pod con qué contenedores, recursos, cachés
5. **¿Qué credenciales necesita y cómo se protegen?** → mínimo privilegio, Vault, nunca en logs
6. **¿Cómo llega a cada entorno?** → GitOps, promoción, aprobaciones
7. **¿Qué pasa si falla?** → notificación, reintentos idempotentes, rollback (`git revert`)
8. **¿Cómo se mide?** → duración, tasa de éxito, métricas DORA

## 8. Seguridad de Jenkins

- **Credenciales** siempre con `withCredentials` o `credentials()`; Jenkins las enmascara en los logs. Nunca `echo` de un secreto ni interpolación Groovy de secretos (`"${TOKEN}"` → mal; `'$TOKEN'` → bien).
- **Origen de las credenciales:** Vault → ESO → Secret → JCasC. No se crean a mano.
- **Sandbox de Groovy:** los Jenkinsfile corren en sandbox; las librerías globales son de confianza. No apruebes firmas de *script approval* sin entenderlas.
- **Autorización:** matrix-auth o role-strategy por carpeta (`apps/<equipo>`), o SSO (OIDC/Keycloak) con grupos.
- **Controlador sin ejecutores** y agentes efímeros.
- **Plugins:** los mínimos, con versión fijada y actualizados (son la mayor superficie de ataque de Jenkins).
- **Builds de imagen sin privilegios** en producción: BuildKit rootless, Buildah u OpenShift Builds (en el laboratorio usamos `privileged` por simplicidad; Kaniko dejó de mantenerse en 2025).

## 9. Operación

| Tema | Práctica |
|---|---|
| Backup | Configuración y jobs en Git; histórico de builds: backup del PVC |
| Actualizaciones | Versión del chart y de plugins fijada; actualizar por PR, probar primero en un Jenkins de staging |
| Rendimiento | Controlador sin builds; cachés (Maven `.m2`, npm) en volúmenes; limpiar builds antiguos (`buildDiscarder`) |
| Observabilidad | Plugin de Prometheus: duración de builds, cola, agentes; alertas sobre cola atascada |
| Escala | Varios controladores por dominio/equipo si uno solo se queda corto |

## 10. Jenkins frente a otras herramientas

| | Jenkins | GitHub Actions / GitLab CI | Tekton (OpenShift Pipelines) |
|---|---|---|---|
| Modelo | Servidor + plugins | SaaS/integrado en el repo | Nativo de Kubernetes (CRDs) |
| Flexibilidad | Máxima (Groovy) | Alta (YAML + acciones) | Alta (tareas en contenedores) |
| Operación | La haces tú (plugins, upgrades) | Mínima | Media (es parte del clúster) |
| Reutilización | Shared libraries | Reusable workflows / CI templates | Tasks y Pipelines reutilizables (Tekton Hub) |
| Encaja cuando… | Ya existe, entornos on-prem complejos, mucha lógica | El código ya vive en GitHub/GitLab | Plataforma OpenShift/Kubernetes-first |

En este repo la misma CI existe en Jenkins (`ci/Jenkinsfile`) y en GitHub Actions
(`.github/workflows/ci.yaml`): compáralas.

## 11. Problemas habituales

| Síntoma | Causa probable | Qué mirar |
|---|---|---|
| El build se queda "Waiting for next available executor" | El pod del agente no arranca | `kubectl -n jenkins get pods`, eventos (imagen, recursos, cuotas) |
| `No such DSL method 'javaServicePipeline'` | La librería no se carga | Falta `@Library('cdx-lib') _` o la librería no está en JCasC |
| `Scripts not permitted to use method …` | Sandbox de Groovy | Mover la lógica a la shared library (trusted) |
| `Could not find credentials entry with ID 'github-pat'` | El Secret no existe o JCasC no lo cargó | `kubectl -n jenkins get externalsecret,secret`, recargar JCasC |
| Permisos en el workspace | Contenedores con usuarios distintos | Mismo UID o `runAsUser` en el pod template |
| `container` no encuentra la herramienta | El nombre del contenedor no coincide con el del pod template | `resources/podTemplates/*.yaml` |
| El job no detecta ramas nuevas | Multibranch sin *traits* de descubrimiento o sin escaneo | `gitBranchDiscovery()`, `periodicFolderTrigger`, webhook |

## 12. Ejercicios

1. Lanza `apps/demo-app` en una rama `feature/x`: ¿qué stages se ejecutan y cuáles se saltan?
2. Crea la etiqueta `v1.0.0` en demo-app: debe abrir una PR de promoción a pre en cdx-gitops.
3. Ejecuta `platform/promote` de pre a pro: observa el `input` y la PR.
4. Mete una vulnerabilidad crítica (imagen base antigua) y comprueba que no llega a dev.
5. Añade a `javaServicePipeline` un stage opcional de tests de integración en paralelo con el escaneo.
6. Escribe `vars/notify.groovy` y úsalo en el `post` de todas las plantillas.
7. Fija la librería en demo-app (`@Library('cdx-lib@v1.0.0')`), cambia `main` de la librería y comprueba que demo-app no se ve afectado.
8. Convierte `apps/demo-app` en un **Organization Folder** que descubra todos tus repos.
