# Clúster `cks`: hardening del plano de control

```bash
./create-cks-cluster.sh                       # endurecido
HARDENED=false ./create-cks-cluster.sh        # (tras kind delete cluster --name cks) sin endurecer, para comparar
```

## 1. Verificar el cifrado de Secrets en etcd

```bash
kubectl create secret generic prueba --from-literal=clave=supersecreta
kubectl -n kube-system exec etcd-cks-control-plane -- etcdctl \
  --endpoints=https://127.0.0.1:2379 \
  --cacert=/etc/kubernetes/pki/etcd/ca.crt \
  --cert=/etc/kubernetes/pki/etcd/server.crt \
  --key=/etc/kubernetes/pki/etcd/server.key \
  get /registry/secrets/default/prueba | hexdump -C | head
```

- **Cifrado:** verás `k8s:enc:aescbc:v1:key1` y bytes ilegibles.
- **Sin cifrar:** verás `supersecreta` en claro. Por eso "base64 no es cifrado".

## 2. Leer la auditoría

```bash
kubectl auth can-i --list --as=system:serviceaccount:default:default
kubectl create rolebinding prueba --clusterrole=view --serviceaccount=default:default
docker exec cks-control-plane sh -c 'tail -n 50 /var/log/kubernetes/audit/audit.log' \
  | jq -c 'select(.objectRef.resource=="rolebindings") | {verb, user: .user.username, ns: .objectRef.namespace, name: .objectRef.name, level}'
```

Ejercicio: crea un Secret y comprueba que en el log aparece con nivel `Metadata` (sin el
valor). ¿Qué pasaría si la regla de Secrets estuviera DESPUÉS de la regla de escrituras?

## 3. Revisar los flags del API server (como en el examen)

```bash
docker exec cks-control-plane cat /etc/kubernetes/manifests/kube-apiserver.yaml | grep -E 'audit|encryption|profiling|authorization-mode|anonymous|admission'
```

En el examen editas ese manifiesto directamente (es un *static pod*): el kubelet reinicia el
API server solo. Si se equivoca un flag, el API server no vuelve: mira
`crictl ps -a` y `crictl logs` en el nodo, o `/var/log/pods/kube-system_kube-apiserver*`.
