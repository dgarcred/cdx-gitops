# ADR-0002: App of Apps con dos árboles: plataforma y negocio

- **Estado:** Aceptada
- **Fecha:** 2026-12-09
- **Decisores:** equipo de plataforma

## Contexto

La plataforma tiene herramientas con dependencias de orden (CRDs antes que recursos, Vault antes que los secretos) y los equipos de producto despliegan muchas veces al día. Ambos tienen permisos y riesgos muy distintos.

## Decisión

Una raíz (`bootstrap/root.yaml`) con dos hijos: **platform** (una Application por herramienta, ordenadas con sync waves y AppProject `platform`) y **workloads** (AppProjects por equipo + ApplicationSet de servicios). Se añade el health check de `Application` a Argo CD para que las olas esperen de verdad.

## Alternativas consideradas

- **Un único árbol:** más simple, pero mezcla permisos y un error de negocio puede bloquear la plataforma.
- **ApplicationSet también para herramientas:** menos ficheros, pero cada herramienta tiene necesidades distintas (opciones de sync, ignoreDifferences) y se pierde claridad.

## Consecuencias

- Permisos y ritmos de cambio separados.
- Más ficheros en `platform/apps`, pero cada uno es explícito y fácil de revisar.
- El orden de arranque queda documentado en el propio código (olas).
