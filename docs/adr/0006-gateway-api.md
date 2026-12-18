# ADR-0006: Gateway API en lugar de Ingress

- **Estado:** Aceptada
- **Fecha:** 2026-12-09
- **Decisores:** equipo de plataforma

## Contexto

Hay que exponer servicios y herramientas. El proyecto ingress-nginx se ha retirado, Ingress está congelado y las funciones avanzadas dependen de anotaciones de cada controlador.

## Decisión

**Gateway API** (canal standard) con un Gateway compartido gestionado por la plataforma y HTTPRoutes de los equipos. Acceso controlado con `allowedRoutes` por etiqueta de namespace y ReferenceGrant.

## Alternativas consideradas

- **Ingress + otro controlador:** funciona, pero es una API sin evolución.
- **Rutas propias de Istio (VirtualService):** potentes pero propietarias.

## Consecuencias

- API estándar y portable entre implementaciones.
- Separación de roles clara entre plataforma y equipos.
- Requiere instalar las CRDs de Gateway API y una implementación (ADR-0007).
