# AppArmor (solo en hosts Linux con AppArmor activo)

En macOS o Windows (Docker Desktop) normalmente no funciona: practica la teoría y los
comandos, que es lo que pide el examen.

```bash
# En el nodo (en el examen: ssh al nodo)
docker cp k8s-deny-write.profile cks-worker:/tmp/
docker exec cks-worker apparmor_parser -q /tmp/k8s-deny-write.profile   # cargar
docker exec cks-worker sh -c 'cat /sys/kernel/security/apparmor/profiles | grep k8s-deny-write'

kubectl apply -f pod-apparmor.yaml     # (si hay varios workers, fija nodeName: cks-worker)
kubectl logs apparmor-demo             # Permission denied · exit=1
```

Claves del examen: el perfil debe estar **cargado en el nodo** donde corre el pod (si no,
el pod no arranca: `Blocked`), y el nombre en `localhostProfile` es el del `profile` del fichero.
