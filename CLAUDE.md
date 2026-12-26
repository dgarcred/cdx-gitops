# cdx-gitops

Repositorio GitOps de la plataforma CDX (laboratorio en kind). Argo CD despliega lo que hay en `main`.
Documentación, comentarios y mensajes de error van en español; commits convencionales en inglés (`feat(charts): ...`).

<!-- Nota para personas (Claude no la recibe): menos de 200 líneas, y solo lo que haga falta en
     TODAS las sesiones. Lo específico de una carpeta va en .claude/rules/. -->

## Lo más importante

- **Llegar a `main` es desplegar.** dev, pre y la plataforma se sincronizan solos; solo pro espera un sync manual. Trabaja en una rama y entra por PR.
- **Los cambios se hacen en Git, no en el clúster.** Argo CD tiene `selfHeal` y revierte lo aplicado a mano. Usa `kubectl` y `argocd` para diagnosticar.
- **Ningún secreto en Git.** Van en Vault, en `secret/cdx/<entorno>/<app>/<nombre>`, y llegan por External Secrets.
- `bootstrap/*.sh` lo ejecuta la persona: crea el clúster y pide credenciales por teclado.

## Cómo se convierte un servicio en manifiestos

`envs/<env>/<app>/app.yaml` → ApplicationSet (`workloads/appsets/services.yaml`) → `charts/golden-paths/<goldenPath>` + `envs/<env>/<app>/values.yaml` → namespace `<team>-<env>`

Los golden paths apenas tienen lógica: las plantillas reales están en `charts/libs/cdx-workloads`, que usa los helpers de `charts/libs/cdx-common`.

## Comandos

| Para | Comando |
|---|---|
| Ver los manifiestos de un servicio | `./scripts/render.sh dev demo-app` |
| Validar antes de dar algo por terminado | `.claude/skills/validar/scripts/validar.sh` |
| Reconstruir dependencias tras tocar `charts/libs/` | `./scripts/build-chart-deps.sh` |
| Comprobar el orden dev → pre → pro | `./scripts/check-promotion-order.sh` |

- `check-promotion-order.sh` compara commits: con cambios sin commitear dice "Sin cambios" aunque los haya.
- `yq` es el de mikefarah (v4), no el de Python.

## Dónde mirar

- Estándares y cómo se hace cumplir cada uno: `docs/08-estandares.md`
- Alta de un servicio: `docs/09-onboarding-servicio.md`
- Diagnóstico: `docs/10-runbooks.md`
- Promoción entre entornos: `docs/12-promocion-entre-entornos.md`
- Por qué algo es como es: `docs/adr/`. Un ADR aceptado no se edita; se escribe otro que lo sustituye.
