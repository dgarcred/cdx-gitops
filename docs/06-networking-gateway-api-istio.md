# 06 · Networking: Gateway API + Istio ambient

## Por qué no NGINX Ingress

| | Ingress (+ NGINX Ingress Controller) | Gateway API |
|---|---|---|
| Estado | El proyecto ingress-nginx se ha retirado; Ingress está "congelado" | Estándar activo de Kubernetes (SIG Network) |
| Funcionalidad avanzada | Anotaciones propietarias de cada controlador | En la especificación: pesos, cabeceras, redirecciones, timeouts |
| Roles | Un único objeto para todo | Separación: infraestructura (GatewayClass), plataforma (Gateway), equipos (HTTPRoute) |
| Multi-namespace | Limitado | Nativo y controlado (allowedRoutes, ReferenceGrant) |
| Portabilidad | Cada controlador es distinto | La misma API para Istio, Envoy Gateway, Cilium, NGINX Gateway Fabric… |

## Los tres roles de Gateway API

```text
GatewayClass "istio"       ← proveedor de infraestructura (lo crea Istio)
   └── Gateway "cdx-gateway"  (istio-ingress)   ← equipo de PLATAFORMA: puertos, hosts, TLS,
         │                                         qué namespaces pueden colgar rutas
         ├── HTTPRoute demo-app (payments-dev)  ← equipos de PRODUCTO: sus rutas
         └── HTTPRoute argocd   (istio-ingress) → Service en argocd (con ReferenceGrant)
```

- `allowedRoutes.namespaces.selector` en el Gateway: solo namespaces con
  `cdx.io/gateway-access=true` pueden publicar rutas. Un equipo no puede "secuestrar" el Gateway.
- **ReferenceGrant**: una ruta de un namespace solo puede apuntar a un Service de otro si
  el namespace destino lo permite explícitamente.

## Por qué Istio es la implementación

Una sola pieza resuelve dos problemas:

1. **Tráfico norte-sur** (entrada): implementa Gateway API → crea el Deployment y el
   Service del Gateway automáticamente.
2. **Tráfico este-oeste** (entre servicios): mTLS, identidad, autorización y
   observabilidad.

## Modo ambient: el mesh sin sidecars

```text
Modo sidecar (clásico)               Modo ambient
┌─────────────┐                      ┌─────────────┐
│ pod         │                      │ pod         │   ← sin cambios, sin reinicio
│ app + envoy │                      │ app         │
└─────────────┘                      └──────┬──────┘
                                     ┌──────▼──────┐
                                     │ ztunnel     │   ← 1 por nodo: mTLS + autorización L4
                                     └──────┬──────┘
                                     ┌──────▼──────┐
                                     │ waypoint    │   ← OPCIONAL, por namespace/servicio: L7
                                     └─────────────┘
```

| | Sidecar | Ambient |
|---|---|---|
| Recursos | Un Envoy por pod | Un ztunnel por nodo (+ waypoints solo donde hagan falta) |
| Alta en el mesh | Inyección + reinicio de pods | Etiqueta en el namespace, sin reinicio |
| Upgrades del mesh | Reiniciar todas las apps | Actualizar ztunnel/waypoints |
| L7 | Siempre | Solo con waypoint |

Componentes instalados (todos con Argo CD): `istio-base` (CRDs), `istiod` (plano de
control, perfil ambient), `istio-cni` (redirige el tráfico al ztunnel) y `ztunnel`.

Alta en el mesh: el ApplicationSet etiqueta los namespaces de servicios con
`istio.io/dataplane-mode=ambient`.

## Acceso desde tu máquina

```bash
kubectl -n istio-ingress port-forward svc/cdx-gateway-istio 8088:80
# localtest.me resuelve a 127.0.0.1, así que no hay que tocar /etc/hosts:
open http://argocd.localtest.me:8088
open http://jenkins.localtest.me:8088
open http://vault.localtest.me:8088
open http://demo-app-dev.localtest.me:8088
```

## Ejercicios (carpeta `examples/`)

| Ejercicio | Qué aprendes |
|---|---|
| `gateway-api/canary.yaml` | Reparto de tráfico por pesos y por cabecera |
| `gateway-api/redirect-and-headers.yaml` | Filtros estándar (sin anotaciones propietarias) |
| `istio/01-verify-mtls.md` | Ver que el tráfico va cifrado e identificado (SPIFFE) |
| `istio/02-authz-l4.yaml` | "Denegar por defecto" y permitir solo al Gateway y al propio namespace |
| `istio/03-waypoint-l7.yaml` | Autorización por método HTTP con un waypoint |

## Diagnóstico rápido

```bash
kubectl get gatewayclass                           # istio y istio-waypoint ACCEPTED
kubectl -n istio-ingress get gateway cdx-gateway   # PROGRAMMED=True
kubectl -n payments-dev get httproute -o yaml | yq '.items[].status'   # Accepted / ResolvedRefs
istioctl ztunnel-config workloads                  # pods en el mesh (protocolo HBONE)
kubectl -n istio-system logs ds/ztunnel --tail=50
```

Si una HTTPRoute no funciona, mira su `status.parents[].conditions`: casi siempre es
`NotAllowedByListeners` (el namespace no tiene la etiqueta) o `RefNotPermitted` (falta un ReferenceGrant).
