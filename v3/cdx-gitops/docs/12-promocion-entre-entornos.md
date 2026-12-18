# 12 · Promoción entre entornos con Pull Requests

## La idea

> **Una imagen, tres entornos, cero recompilaciones.** La imagen se construye y firma una
> sola vez (en `main` del servicio). Promocionar es cambiar *qué versión* declara cada
> entorno en `cdx-gitops`, y ese cambio entra **por Pull Request**: la PR es la petición
> de cambio, su revisión es la aprobación y el merge queda auditado en Git.

## Estrategia de Git

### Repositorio del servicio (código): trunk-based

- `main` siempre desplegable; ramas cortas (`feature/*`, `fix/*`) que entran por PR.
- **Releases = etiquetas** `vX.Y.Z` sobre un commit de `main` ya construido. No hay ramas `release/*` ni `develop`.
- Hotfix: rama `hotfix/*` desde la etiqueta en producción → PR a `main` → nueva etiqueta `vX.Y.Z+1`.

### Repositorio de configuración (`cdx-gitops`): una rama, una carpeta por entorno

- **Una sola rama de larga vida: `main`** = estado deseado de TODOS los entornos.
- Cada entorno es una **carpeta** (`envs/dev`, `envs/pre`, `envs/pro`), no una rama.
- Promociones en ramas efímeras con nombre fijo `promote/<servicio>-<entorno>` que se
  reescriben (force push) → como mucho **una PR abierta** por servicio y entorno, siempre
  con la última candidata.

> **Antipatrón: una rama por entorno** (`dev`, `pre`, `pro` y merges entre ellas).
> Las ramas divergen (cambios que solo están en una), los merges arrastran cosas que no
> querías promocionar, no ves el estado de todos los entornos de un vistazo y el
> rollback es confuso. Carpetas por entorno + PR = promoción explícita y selectiva.

### Protección de `main` en cdx-gitops (GitHub → Settings → Branches)

| Regla | Para qué |
|---|---|
| Require a pull request before merging | Nada entra sin PR… |
| …excepto el bot de Jenkins en `envs/dev/**` | dev es despliegue continuo (commit directo) |
| Require status checks: `continuous-integration/jenkins/pr-merge` y/o `ci / validate` | La CI de configuración debe estar en verde |
| Require review from Code Owners | `CODEOWNERS`: pre → equipo; pro → equipo + release managers |
| Require approvals: 1 (pre) / 2 (pro, vía CODEOWNERS) | Cuatro ojos en producción |
| Dismiss stale approvals | Si la PR cambia, hay que volver a aprobar |
| Require linear history | Historial limpio, `git revert` sencillo |

> GitHub no permite reglas distintas por carpeta en la protección de rama: lo resuelven
> **CODEOWNERS** (quién aprueba cada ruta) y, si hace falta, *rulesets* con exenciones para
> el bot. En GitLab: *protected branches* + *approval rules* por ruta.

## Disparadores (triggers)

| Evento | Dónde | Pipeline / acción | Resultado |
|---|---|---|---|
| PR abierta o actualizada | repo del servicio | `javaServicePipeline` (build de PR) | Secretos, build, tests, Dockerfile, dependencias/IaC. **No publica nada.** Estado del build en la PR |
| Merge a `main` | repo del servicio | `javaServicePipeline` (rama main) | Imagen `1.0.42-3f9c2ab` + alias `sha-3f9c2ab` → escaneo → SBOM → firma → **commit en `envs/dev`** → **PR `promote/<app>-pre`** |
| Commit en `envs/dev` | cdx-gitops | Argo CD (auto-sync) | Despliegue en dev |
| PR `promote/<app>-pre` abierta | cdx-gitops | `chartPipeline` (build de PR) + GitHub Actions | Lint, orden de promoción, render, kubeconform, Kyverno, Trivy config → *status checks* |
| Merge de la PR a pre | cdx-gitops | Argo CD (auto-sync) | Despliegue en pre |
| Etiqueta `vX.Y.Z` | repo del servicio | `javaServicePipeline` (build de tag) | **Sin recompilar**: `sha-3f9c2ab` → etiqueta `X.Y.Z`, verificación de firma → **PR `promote/<app>-pro`** |
| Merge de la PR a pro | cdx-gitops | Argo CD | `demo-app-pro` **OutOfSync** (pro no es automático) |
| Sync manual en ventana de cambio | Argo CD | Persona autorizada (rol del AppProject) | Despliegue en pro |
| Excepciones (hotfix, repetir, volver atrás) | Jenkins | `platform/promote` (parámetros + `input`) | PR de promoción manual |

**Cómo detecta Jenkins los eventos:** en producción, **webhook de GitHub** → Jenkins
(Multibranch con fuente GitHub). En el laboratorio Jenkins es local y GitHub no puede
llamarlo: el Multibranch **escanea cada 2 minutos** (`periodicFolderTrigger`). Alternativa
para el lab: un relay de webhooks (p. ej. smee.io).

## Flujo completo

```mermaid
sequenceDiagram
  autonumber
  actor Dev as Desarrollador
  participant App as Repo demo-app
  participant J as Jenkins
  participant R as Registro
  participant G as cdx-gitops
  participant A as Argo CD
  actor RM as Release manager

  Dev->>App: PR feature/x
  App->>J: build de PR (checks)
  Dev->>App: merge a main
  App->>J: build de main
  J->>R: imagen 1.0.42-3f9c2ab + sha-3f9c2ab (firmada + SBOM)
  J->>G: commit envs/dev (tag + digest)
  G->>A: dev auto-sync
  J->>G: PR promote/demo-app-pre
  G->>J: CI de la PR (status checks)
  Dev->>G: aprueba y mergea
  G->>A: pre auto-sync
  Dev->>App: tag v1.4.0
  App->>J: build del tag
  J->>R: retag sha-3f9c2ab → 1.4.0 (mismo digest) + verificar firma
  J->>G: PR promote/demo-app-pro
  RM->>G: aprueba (CODEOWNERS) y mergea
  RM->>A: sync manual de pro en la ventana de cambios
```

## Garantías que da el diseño

| Garantía | Cómo |
|---|---|
| Lo que llega a pro es exactamente lo que se probó en pre | Referencia por **digest** (`repo:tag@sha256:…`) en los values |
| Nadie se salta un entorno | `scripts/check-promotion-order.sh` en la CI de la PR |
| Nada sin firmar llega al clúster | `cosign verify` antes de la PR a pro + Kyverno `verifyImages` en admisión |
| Toda promoción está aprobada y auditada | PR + CODEOWNERS + historial de Git |
| No hay PRs acumuladas | Rama de promoción con nombre fijo (se actualiza la existente) |
| Producción cambia cuando se decide | Sin auto-sync en pro + `syncWindows` en el AppProject |

## Rollback

1. **Lo normal:** `git revert` del commit de promoción en cdx-gitops (por PR) → Argo CD vuelve a la versión anterior. Es el mismo flujo que una promoción.
2. **Urgente:** en Argo CD, *History and Rollback* a la revisión anterior (desactiva el auto-sync de esa app); después se alinea Git con un revert para que Git vuelva a ser la verdad.

## Evolución: automatizar también producción

Con despliegues progresivos (**Argo Rollouts**: canary 10 % → 50 % → 100 % con análisis
automático de métricas y rollback automático), el sync de pro puede ser automático tras
el merge de la PR. Es el siguiente nivel de madurez (ADR-0012).

## Cómo contarlo en la entrevista (1 minuto)

> "En el repo de cada servicio, trunk-based: PR para validar, main para construir y firmar
> una única imagen, y las releases son etiquetas. En el repo GitOps hay una sola rama, una
> carpeta por entorno: nada de una rama por entorno. Jenkins despliega en dev con un commit
> directo y abre una PR de promoción a pre; una etiqueta de release no recompila, reetiqueta
> la misma imagen, verifica su firma y abre la PR a pro. La CI valida cada PR, incluido que
> la versión haya pasado por el entorno anterior, CODEOWNERS decide quién aprueba y en
> producción la sincronización es manual dentro de una ventana de cambios. Como todo va por
> digest, lo que llega a producción es exactamente lo que se probó."
