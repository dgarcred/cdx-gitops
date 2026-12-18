# ADR-0004: Golden paths con library charts de Helm

- **Estado:** Aceptada
- **Fecha:** 2026-12-09
- **Decisores:** equipo de plataforma

## Contexto

Cada equipo escribía sus propios charts: inconsistencias de etiquetas, seguridad y recursos, y un análisis de rightsizing mostró desperdicio por valores fijos copiados entre servicios.

## Decisión

Dos library charts (`cdx-common` con convenciones y `cdx-workloads` con objetos) y charts arquetipo (`web-service`, `worker`, `cronjob`) con valores por defecto seguros, perfiles de tamaño y `values.schema.json`. Los servicios solo aportan values. Los golden paths se versionan con SemVer y etiquetas `<chart>-v<versión>`.

## Alternativas consideradas

- **Un chart por servicio:** máxima libertad, mínima consistencia.
- **Un único chart genérico con todo configurable:** se convierte en un chart enorme con cientos de opciones.
- **Kustomize con bases y overlays:** válido, pero sin validación de contrato ni plantillas con lógica (perfiles, convenciones).

## Consecuencias

- Seguridad y buenas prácticas por defecto en todos los servicios.
- La plataforma mantiene las librerías y su compatibilidad (tests unitarios, versionado).
- Casos muy especiales pueden quedar fuera del golden path: se documentan y, si se repiten, se convierten en un nuevo arquetipo.
