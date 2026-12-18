# Verificar mTLS en modo ambient

Los namespaces `payments-*` tienen `istio.io/dataplane-mode=ambient` (lo pone el
ApplicationSet). Todo el tráfico entre sus pods pasa por **ztunnel** con mTLS,
sin sidecars y sin reiniciar los pods.

```bash
# Instala istioctl con la MISMA versión que tu Istio
istioctl version

# Pods capturados por ambient (columna PROTOCOL = HBONE)
istioctl ztunnel-config workloads | grep payments

# Logs de ztunnel: verás las conexiones con identidades SPIFFE
kubectl -n istio-system logs ds/ztunnel --tail=20

# Genera tráfico desde otro pod del mesh
kubectl -n payments-dev run curl --image=curlimages/curl:8.10.1 --restart=Never \
  --overrides='{"spec":{"securityContext":{"runAsNonRoot":true,"runAsUser":100},"containers":[{"name":"curl","image":"curlimages/curl:8.10.1","command":["sleep","3600"],"resources":{"requests":{"cpu":"10m","memory":"16Mi"},"limits":{"memory":"32Mi"}}}]}}'
kubectl -n payments-dev exec curl -- curl -s demo-app
```

Qué contar en la entrevista: "En ambient, la identidad de cada workload es su
ServiceAccount (SPIFFE). ztunnel cifra con mTLS todo el tráfico L4 por nodo y, solo
si necesito políticas L7 (rutas, cabeceras, reintentos), despliego un waypoint
para ese namespace o servicio."
