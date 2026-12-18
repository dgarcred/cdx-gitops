# Seguridad en tiempo de ejecución

## Falco (detección de amenazas)

Falco observa las **llamadas al sistema** de todos los contenedores (eBPF) y alerta con
reglas: shell en un contenedor, lectura de `/etc/shadow`, escritura en `/bin`, conexión
saliente inesperada, uso de `kubectl exec`…

```bash
# Activar en la plataforma (opcional): mover a platform/apps/ y fijar versión
git mv platform/apps-optional/70-falco.yaml platform/apps/ && ./scripts/pin-chart-versions.sh

# O rápido en el clúster cks:
helm repo add falcosecurity https://falcosecurity.github.io/charts
helm install falco falcosecurity/falco -n falco --create-namespace --set driver.kind=modern_ebpf --set tty=true

# Provocar alertas
kubectl -n payments-dev exec -it deploy/demo-app -- sh -c 'cat /etc/shadow; exit'
kubectl -n falco logs -l app.kubernetes.io/name=falco -c falco --tail=20 | grep -E 'Warning|Notice|Critical'
```

Ejercicio CKS típico: *"encuentra con Falco qué pod está ejecutando X y redúcelo a 0
réplicas"*, o *"modifica la regla Y para que la salida incluya el nombre del pod"*.
Las reglas viven en `/etc/falco/falco_rules.yaml` (no se editan) y en
`falco_rules.local.yaml` / `rules.d/` (tus reglas y *overrides*).

## Contenedores inmutables

Un contenedor que no puede escribir en su sistema de ficheros no puede descargar
herramientas ni modificar binarios. `readOnlyRootFilesystem: true` + `emptyDir` solo
donde haga falta (ver `../pod-security/restricted-pod.yaml`).

## Aislamiento fuerte (teoría para el examen)

**RuntimeClass** con un sandbox como **gVisor** (`runsc`) o **Kata Containers**: el
contenedor no comparte el kernel del host directamente.

```yaml
apiVersion: node.k8s.io/v1
kind: RuntimeClass
metadata:
  name: gvisor
handler: runsc
---
# en el pod:
spec:
  runtimeClassName: gvisor
```
