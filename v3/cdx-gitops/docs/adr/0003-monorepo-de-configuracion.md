# ADR-0003: Monorepo de configuración con catálogo de servicios

- **Estado:** Aceptada
- **Fecha:** 2026-12-09
- **Decisores:** equipo de plataforma

## Contexto

Hay que decidir dónde vive la configuración de despliegue: junto al código de cada servicio, en un repo de configuración por servicio o en un único repo.

## Decisión

Un único repo de configuración (`cdx-gitops`) con un **catálogo**: `envs/<entorno>/<servicio>/{app.yaml,values.yaml}`. Un ApplicationSet con el generador de ficheros de Git crea las Applications. CODEOWNERS asigna la revisión de cada carpeta.

## Alternativas consideradas

- **Configuración en el repo del código:** cómodo para el desarrollador, pero mezcla ciclos de vida (un cambio de réplicas dispara el CI del código) y complica la promoción.
- **Un repo de configuración por servicio:** aislamiento y permisos finos por equipo (es el modelo de muchas organizaciones), a cambio de muchos repos y de que los cambios transversales requieran muchas PRs.

## Consecuencias

- Cambios transversales (subir el golden path a todos) en una sola PR.
- Visión global del estado de todos los entornos.
- Los permisos por equipo dependen de CODEOWNERS y de la protección de ramas, no de repos separados.
- Si el número de equipos crece mucho, se puede partir por dominios sin cambiar el modelo.
