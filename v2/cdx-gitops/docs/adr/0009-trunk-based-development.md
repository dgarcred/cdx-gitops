# ADR-0009: Trunk-based development y versionado

- **Estado:** Aceptada
- **Fecha:** 2026-12-09
- **Decisores:** equipo de plataforma

## Contexto

Hay que definir cómo se integra el código y cómo se versionan imágenes, charts y librerías para que los pipelines y las promociones sean predecibles.

## Decisión

**Trunk-based development**: ramas cortas, PR con CI y revisión, `main` siempre desplegable. Imágenes con etiqueta `<versión>.<build>-<sha>` en main y `X.Y.Z` en releases (etiquetas `vX.Y.Z`). SemVer para charts y librerías. Commits convencionales.

## Alternativas consideradas

- **GitFlow:** ramas largas (develop, release); más ceremonia y conflictos, encaja con entregas poco frecuentes.
- **Etiquetas por fecha:** trazables, pero sin información de compatibilidad.

## Consecuencias

- Integración continua real y menos conflictos.
- Requiere buena cobertura de tests y feature flags para funcionalidad incompleta.
- La trazabilidad imagen ↔ commit es directa.
