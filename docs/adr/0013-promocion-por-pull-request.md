# ADR-0013: Promoción entre entornos por Pull Request con imagen inmutable

- **Estado:** Aceptada
- **Fecha:** 2026-12-10
- **Decisores:** equipo de plataforma
- **Relacionado:** ADR-0001, ADR-0009, ADR-0012, ADR-0014

## Contexto

Hay que llevar cada versión de dev a pre y a pro con control de cambios, sin recompilar y
con trazabilidad completa. Opciones habituales: una rama de Git por entorno, despliegue
desde el CI con aprobaciones en Jenkins, o cambios declarativos por PR.

## Decisión

- `cdx-gitops` tiene **una sola rama (`main`)** y **una carpeta por entorno**.
- dev: commit directo del bot de Jenkins (despliegue continuo).
- pre: Jenkins abre/actualiza la PR `promote/<app>-pre` tras cada build de `main`.
- pro: una **etiqueta `vX.Y.Z`** en el servicio reetiqueta la misma imagen (sin recompilar),
  verifica su firma y abre la PR `promote/<app>-pro`.
- Las PR exigen CI en verde (incluida la comprobación del orden de promoción) y la
  aprobación de CODEOWNERS. pro se sincroniza a mano dentro de la ventana de cambios.
- Las imágenes se referencian por **digest**.

## Alternativas consideradas

- **Rama por entorno con merges:** ramas divergentes, promociones no selectivas, rollback confuso.
- **Aprobación con `input` en Jenkins y despliegue desde el CI:** la aprobación queda en el log
  de Jenkins, no en Git; el CI necesita credenciales de clúster.
- **Herramientas de promoción dedicadas (Kargo, Argo CD Image Updater):** interesantes;
  añaden otra pieza. Kargo es una buena evolución si crece el número de servicios y etapas.

## Consecuencias

- Toda promoción es una PR revisable, auditada y reversible con `git revert`.
- Lo que llega a pro es bit a bit lo probado en pre (digest + firma).
- Jenkins necesita un token con permiso de escritura en cdx-gitops (mínimo privilegio:
  *fine-grained token* solo para ese repo) y el bot debe poder hacer push directo en `envs/dev`.
