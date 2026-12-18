# RBAC y ServiceAccounts: mínimo privilegio

## Ejercicio 1 · Una identidad que solo puede leer pods de su namespace

```bash
kubectl create ns rbac-lab
kubectl -n rbac-lab apply -f pod-reader.yaml
kubectl auth can-i list pods -n rbac-lab --as=system:serviceaccount:rbac-lab:monitor     # yes
kubectl auth can-i list pods -n default  --as=system:serviceaccount:rbac-lab:monitor     # no
kubectl auth can-i get secrets -n rbac-lab --as=system:serviceaccount:rbac-lab:monitor   # no
kubectl auth can-i --list -n rbac-lab --as=system:serviceaccount:rbac-lab:monitor
```

## Ejercicio 2 · Encontrar permisos peligrosos

```bash
# ¿Quién es cluster-admin?
kubectl get clusterrolebindings -o json | jq -r '.items[] | select(.roleRef.name=="cluster-admin") | "\(.metadata.name): \([.subjects[]? | "\(.kind)/\(.name)"] | join(", "))"'

# ¿Roles con comodines (verbs o resources "*")?
kubectl get clusterroles -o json | jq -r '.items[] | select(any(.rules[]?; (.verbs // [] | index("*")) or (.resources // [] | index("*")))) | .metadata.name' | grep -v '^system:'

# ¿Quién puede leer Secrets en payments-dev? (en el clúster de la plataforma)
kubectl auth can-i get secrets -n payments-dev --as=system:serviceaccount:payments-dev:demo-app   # debe ser no
```

## Ejercicio 3 · Tokens de ServiceAccount

```bash
# Un pod con la SA por defecto lleva un token montado que permite hablar con la API:
kubectl -n rbac-lab run t --image=curlimages/curl:8.11.1 -- sleep 3600
kubectl -n rbac-lab exec t -- ls /var/run/secrets/kubernetes.io/serviceaccount/
# Mitigaciones: automountServiceAccountToken: false (en la SA o en el pod) — el golden path
# ya lo hace — y tokens de corta duración (TokenRequest, los que usa ESO con Vault).
kubectl -n rbac-lab create token monitor --duration=10m
```

**Permisos especialmente peligrosos** (para la entrevista): `secrets get/list`, `pods/exec`,
`create pods` en namespaces con SAs privilegiadas, `escalate`/`bind` sobre roles,
`impersonate`, `nodes/proxy` y cualquier `*`.
