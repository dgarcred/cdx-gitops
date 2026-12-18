# ADR-0012: Sincronización automática en dev y pre, manual en pro

- **Estado:** Aceptada
- **Fecha:** 2026-12-09
- **Decisores:** equipo de plataforma

## Contexto

La automatización total acelera dev, pero producción necesita control de cambios y la posibilidad de elegir el momento del despliegue.

## Decisión

dev y pre con `automated` (prune + selfHeal). pro **sin sincronización automática**: el cambio llega por PR aprobada y se sincroniza a mano, dentro de las **ventanas de cambio** del AppProject (sin despliegues los viernes por la tarde).

## Alternativas consideradas

- **Automático en todos los entornos:** máxima velocidad; exige mucha madurez en pruebas y despliegues progresivos.
- **Manual en todos:** seguro pero lento y propenso a errores.

## Consecuencias

- Producción controlada y auditada (PR + sincronización registrada).
- Siguiente paso de madurez: despliegues progresivos (Argo Rollouts con canary y análisis automático) para poder automatizar también pro.
