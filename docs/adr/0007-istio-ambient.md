# ADR-0007: Istio en modo ambient como service mesh e implementación de Gateway API

- **Estado:** Aceptada
- **Fecha:** 2026-12-09
- **Decisores:** equipo de plataforma

## Contexto

Necesitamos mTLS e identidad entre servicios, autorización y una implementación de Gateway API. El modelo de sidecars consume recursos y obliga a reiniciar pods en cada alta o actualización del mesh.

## Decisión

**Istio en modo ambient**, instalado con Helm desde Argo CD (base, istiod, cni, ztunnel), que además implementa Gateway API para la entrada. Alta en el mesh por etiqueta de namespace. Waypoints solo donde haga falta L7.

## Alternativas consideradas

- **Istio con sidecars:** maduro y con L7 en todas partes, pero más costoso de operar.
- **Linkerd:** sencillo y ligero; menos funcionalidades y otra pieza para la entrada.
- **Cilium (eBPF):** muy potente en red; cambiar el CNI tiene más impacto.
- **Envoy Gateway + sin mesh:** resuelve la entrada pero no el tráfico entre servicios.

## Consecuencias

- Una pieza para entrada y tráfico interno.
- mTLS en todo el tráfico de servicios sin cambios en las apps.
- La plataforma debe vigilar la compatibilidad de versiones entre las piezas de Istio (misma versión en los cuatro charts).
