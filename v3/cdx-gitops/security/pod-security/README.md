# Pod Security Admission (PSA) y securityContext

**Pod Security Standards** (nativos de Kubernetes, sustituyen a PodSecurityPolicy):
`privileged` (sin restricciones) · `baseline` (evita lo peligroso conocido) · `restricted`
(buenas prácticas de hardening). Se activan con **etiquetas en el namespace**, en tres modos:
`enforce` (rechaza), `warn` (avisa al usuario) y `audit` (lo apunta en la auditoría).

En la plataforma, el ApplicationSet pone `enforce=restricted` en todos los namespaces de
servicios y el golden path ya lo cumple. Kyverno añade reglas que PSA no cubre
(recursos, etiquetas, registros, firmas): **defensa en profundidad**.

## Ejercicios

```bash
kubectl create ns psa-lab

# 1. ¿Qué pods ROMPERÍAN si activo restricted? (truco muy útil, también en el examen)
kubectl -n kube-system label ns kube-system pod-security.kubernetes.io/enforce=restricted --dry-run=server

# 2. Activa restricted y prueba un pod "normal"
kubectl label ns psa-lab pod-security.kubernetes.io/enforce=restricted
kubectl -n psa-lab run nginx --image=nginx:1.27
#  → Error: violates PodSecurity "restricted:latest": allowPrivilegeEscalation != false,
#    unrestricted capabilities, runAsNonRoot != true, seccompProfile...

# 3. Arréglalo con el pod de este directorio (lee cada campo del securityContext)
kubectl -n psa-lab apply -f restricted-pod.yaml
kubectl -n psa-lab exec hardened -- id            # uid=101, no root
kubectl -n psa-lab exec hardened -- touch /x      # Read-only file system
kubectl -n psa-lab exec hardened -- touch /tmp/x  # OK (emptyDir)
```

4. Intenta crear un pod con `privileged: true` o `hostNetwork: true` en `baseline` y en `restricted`. ¿Cuál lo permite?
5. Diferencia entre `runAsNonRoot: true` (el kubelet comprueba que el UID no sea 0) y `runAsUser: 1000` (fuerza el UID).
