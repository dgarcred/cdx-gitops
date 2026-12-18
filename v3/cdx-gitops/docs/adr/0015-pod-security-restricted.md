# ADR-0015: Pod Security Admission "restricted" + Kyverno

- **Estado:** Aceptada
- **Fecha:** 2026-12-10
- **Decisores:** equipo de plataforma

## Contexto

PodSecurityPolicy se eliminó en Kubernetes 1.25. Necesitamos impedir pods privilegiados o
inseguros en los namespaces de servicios, con un control nativo y estándar.

## Decisión

Todos los namespaces de servicios llevan `pod-security.kubernetes.io/enforce=restricted`
(más `warn` y `audit`), puestas por el ApplicationSet. El golden path cumple el perfil por
defecto. Kyverno complementa con reglas que PSA no cubre (recursos, etiquetas, `latest`,
registros, firmas).

## Alternativas consideradas

- **Solo Kyverno:** posible, pero PSA es nativo, sin dependencias y es lo que esperan los auditores (y el CKS).
- **Perfil baseline:** menos fricción, pero permite root y capabilities por defecto.

## Consecuencias

- Pods privilegiados imposibles en los namespaces de negocio (las herramientas de plataforma viven en sus propios namespaces).
- Algunas imágenes de terceros necesitarán adaptarse (usuario no root, puertos > 1024).
- Equivalente en OpenShift: SCC `restricted-v2` (que ya es el comportamiento por defecto).
