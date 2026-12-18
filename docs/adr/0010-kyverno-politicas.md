# ADR-0010: Kyverno para políticas de admisión

- **Estado:** Aceptada
- **Fecha:** 2026-12-09
- **Decisores:** equipo de plataforma

## Contexto

Los estándares (recursos, sin root, sin latest, etiquetas) deben cumplirse aunque alguien no use el golden path o aplique algo a mano.

## Decisión

**Kyverno** con políticas en YAML gestionadas por Argo CD, aplicadas a los namespaces de servicios (etiqueta `cdx.io/team`). Las políticas nuevas empiezan en **Audit** y pasan a **Enforce** tras revisar los PolicyReports. También se ejecutan en CI con la CLI de Kyverno.

## Alternativas consideradas

- **OPA Gatekeeper:** muy potente, pero las políticas en Rego tienen más curva de aprendizaje.
- **ValidatingAdmissionPolicy (nativo, CEL):** sin componentes extra; menos funcionalidades (mutación, generación, informes). Buena evolución futura para políticas simples.
- **Solo revisión en PR:** no protege de cambios manuales.

## Consecuencias

- Estándares verificables y con mensajes claros para los equipos.
- Kyverno pasa a estar en el camino crítico de la admisión: configuración de alta disponibilidad en producción.
- Las mismas políticas en CI (shift left) y en el clúster.
