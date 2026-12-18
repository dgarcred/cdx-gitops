# seccomp: limitar las llamadas al sistema

```bash
kubectl config use-context kind-cks
# 1. Copiar el perfil a TODOS los nodos (en el examen: a mano en el nodo indicado)
for n in $(kind get nodes --name cks); do
  docker exec "$n" mkdir -p /var/lib/kubelet/seccomp/profiles
  docker cp deny-chmod.json "$n":/var/lib/kubelet/seccomp/profiles/deny-chmod.json
done
# 2. Desplegar y comprobar
kubectl apply -f pod-seccomp.yaml
kubectl logs seccomp-demo      # chmod: /tmp/f: Operation not permitted · exit=1
```

- `RuntimeDefault`: el perfil por defecto del runtime (bloquea ~40 syscalls peligrosas). Es lo que exige el perfil `restricted` de PSA y lo que pone el golden path.
- `Localhost`: perfil propio (más estricto, p. ej. generado con el Security Profiles Operator).
- `Unconfined`: sin filtro. Evítalo.
