---
paths:
  - "platform/**"
  - "bootstrap/**"
  - "workloads/**"
---

# Plataforma y App of Apps

- El orden real lo da la anotación `argocd.argoproj.io/sync-wave`, no el número del nombre del fichero. Olas: proyecto -100, CRDs y Argo CD -30, operadores -20, Istio -15, Vault y políticas -10, Gateway y stores -5, Jenkins 0, rutas 5.
- Herramienta nueva: Application en `platform/apps/`, values en `platform/values/`, y su repositorio Helm en `sourceRepos` de `00-project-platform.yaml` (si falta, Argo CD la rechaza) y en `REPOS` de `scripts/pin-chart-versions.sh`.
- `istio-base`, `istiod`, `istio-cni` y `ztunnel` llevan siempre la misma versión.
- Kyverno se queda por debajo del chart 3.10: esa versión rechaza las `ClusterPolicy` de este repo.
- `pin-chart-versions.sh` actualiza TODAS las herramientas a la última versión. Para subir una sola, edita su `targetRevision`.
- Las políticas de Kyverno nuevas entran en `Audit` y pasan a `Enforce` cuando no hay incumplimientos.
- En `workloads/appsets/services.yaml` las etiquetas de namespace están repetidas en `template` y en `templatePatch`: cambia las dos.
- No añadas `prune: true` ni finalizer a `10-argocd.yaml`: borrar esa Application desinstalaría Argo CD.
