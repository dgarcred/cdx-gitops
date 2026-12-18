# NetworkPolicies: denegar por defecto

Por defecto en Kubernetes **todos los pods pueden hablar con todos**. El patrón del CKS:
1. `default-deny` (entrada y salida) en el namespace.
2. Permitir DNS (si no, nada resuelve nombres).
3. Permitir solo los flujos necesarios.

> Requisito: un CNI que aplique NetworkPolicies. kind (kindnet) las soporta desde la
> v0.24; compruébalo con el ejercicio 2. Si el tráfico NO se bloquea, crea el clúster con
> `disableDefaultCNI: true` e instala Calico.
>
> En la plataforma, Istio ambient añade una capa más (AuthorizationPolicy, L4/L7 por
> identidad). NetworkPolicy (L3/L4 por IP/etiquetas) e Istio son complementarios.

## Ejercicio

```bash
kubectl config use-context kind-cks
kubectl create ns np-lab
kubectl -n np-lab run web --image=nginxinc/nginx-unprivileged:1.27-alpine --port=8080 --labels=app=web
kubectl -n np-lab expose pod web --port=80 --target-port=8080
kubectl -n np-lab run client --image=curlimages/curl:8.11.1 --labels=app=client -- sleep 3600
kubectl -n np-lab run intruso --image=curlimages/curl:8.11.1 --labels=app=intruso -- sleep 3600

# 1. Antes: todos llegan
kubectl -n np-lab exec client  -- curl -s -m 3 -o /dev/null -w '%{http_code}\n' web
kubectl -n np-lab exec intruso -- curl -s -m 3 -o /dev/null -w '%{http_code}\n' web

# 2. Denegar todo → ambos fallan (timeout)
kubectl -n np-lab apply -f 01-default-deny.yaml

# 3. Permitir DNS y solo client → web
kubectl -n np-lab apply -f 02-allow-dns.yaml -f 03-allow-client-to-web.yaml
kubectl -n np-lab exec client  -- curl -s -m 3 -o /dev/null -w '%{http_code}\n' web   # 200
kubectl -n np-lab exec intruso -- curl -s -m 3 -o /dev/null -w '%{http_code}\n' web   # timeout
```

4. Escribe una política que permita a `web` recibir tráfico **solo** desde el namespace `istio-ingress` (selector de namespace por `kubernetes.io/metadata.name`).
5. Bloquea la salida a `169.254.169.254` (metadatos de la nube: robo de credenciales en un pod comprometido) con `ipBlock` y `except`.
