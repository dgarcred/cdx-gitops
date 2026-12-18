# ADR-0011: Perfiles de recursos (t-shirt sizing)

- **Estado:** Aceptada
- **Fecha:** 2026-12-09
- **Decisores:** equipo de plataforma

## Contexto

Un análisis de rightsizing en una plataforma real mostró eficiencia de CPU decreciente hacia producción (del 29 % al 11 %) porque todos los servicios heredaban requests fijos de un chart compartido.

## Decisión

El golden path ofrece perfiles `small`, `medium`, `large` y `custom`. Siempre hay requests de CPU/memoria y límite de memoria; **sin límite de CPU** por defecto. Los valores se revisan con datos (Prometheus/KRR) tras un periodo de muestreo.

## Alternativas consideradas

- **Valores libres por servicio:** máxima precisión, pero en la práctica se copian valores sin criterio.
- **VPA automático:** útil como recomendador; aplicarlo en automático puede reiniciar pods en momentos no deseados.

## Consecuencias

- Valores razonables por defecto y menos desperdicio.
- Un perfil nuevo es un cambio del estándar (versión del chart).
- Necesitamos observabilidad de consumo real para ajustar los perfiles.
