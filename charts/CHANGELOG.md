# Changelog de los golden paths

Formato: [Keep a Changelog](https://keepachangelog.com/es-ES/). Versionado: SemVer.

## 0.3.0 · 2026-12-26

### Añadido
- Con `readOnlyRootFilesystem: true` se monta un `emptyDir` en `/tmp`, para las aplicaciones
  que necesitan escribir ficheros temporales.

### Compatibilidad
- Compatible con 0.2.x: el valor por defecto sigue siendo `false`.

## 0.2.0 · 2026-12-10

### Añadido
- `image.digest`: si se indica, la imagen se referencia como `repo:tag@sha256:…` (inmutable).
  El pipeline de Jenkins lo rellena con el digest de la imagen escaneada y firmada.
- Validación del formato del digest (plantilla y `values.schema.json`).

### Compatibilidad
- Compatible con 0.1.x: sin `image.digest` el comportamiento no cambia.

## 0.1.0 · 2026-12-09

- Versión inicial: `cdx-common`, `cdx-workloads`, `web-service`, `worker`, `cronjob`.
