---
paths:
  - "charts/**"
---

# Charts

- **Tras tocar `charts/libs/`, ejecuta `./scripts/build-chart-deps.sh`** e incluye los `.tgz` y `Chart.lock` en el cambio. Los golden paths renderizan el `.tgz` de su carpeta `charts/`, no el código de `libs/`: sin reconstruir, el render sale bien pero con la versión antigua.
- Un cambio en `libs/` afecta a los tres golden paths. Un cambio en cualquier chart llega a todos los servicios con `chartRevision: main`: comprueba qué entornos lo usan antes de valorar el riesgo.
- Al subir la versión de una librería, actualiza también `dependencies[].version` en los charts que la usan, y anótalo en `charts/CHANGELOG.md`.
- Un value nuevo en `web-service` va en `values.yaml` y en `values.schema.json`. `worker` y `cronjob` no tienen schema: ahí solo validan las plantillas.
- Los errores de plantilla usan `required` o `fail` y empiezan por `cdx:`.
- Cambio de comportamiento en `web-service` → test en `tests/*_test.yaml` (helm-unittest).
- No relajes el `securityContext`: los namespaces aplican Pod Security `restricted` y el pod sería rechazado.
