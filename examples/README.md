# Ejercicios

Manifiestos para practicar a mano (`kubectl apply -f ...`). **No los gestiona Argo CD**
a propósito: son experimentos. Cuando un patrón te convenza, muévelo al chart golden path
o a `platform/manifests/` y pasará a ser parte del estándar.

| Carpeta | Ejercicio |
|---|---|
| `gateway-api/` | Canary con pesos, cabeceras y redirecciones con HTTPRoute |
| `istio/` | mTLS en ambient, autorización L4 con ztunnel y L7 con waypoint |
| `vault/` | Rotación de un secreto y cómo llega al pod |
