# Simulacros CKS

Tareas cortas con el estilo del examen. **Cronométrate**: la gestión del tiempo es el
mayor riesgo del examen (igual que en la CKA). Objetivo: 6–8 minutos por tarea.

> Datos del examen (compruébalos en la web de la Linux Foundation, cambian):
> - Requisito: **CKA vigente**. 2 horas, ~15–20 tareas prácticas, entorno remoto.
> - Documentación permitida: kubernetes.io y la de las herramientas del temario (Falco, Trivy, AppArmor…).
> - Temario (aprox.): Cluster Setup 15 % · Cluster Hardening 15 % · System Hardening 10 % ·
>   Minimize Microservice Vulnerabilities 20 % · Supply Chain Security 20 % ·
>   Monitoring, Logging & Runtime Security 20 %.

Preparación del entorno (como en el examen):

```bash
alias k=kubectl
export do="--dry-run=client -o yaml"      # k run x --image=y $do > x.yaml
export now="--force --grace-period=0"
kubectl config use-context kind-cks
```

---

## Cluster Setup

**D1 · NetworkPolicy.** En `np-lab`, deniega todo el tráfico y permite solo que los pods
`app=client` lleguen a `app=web` por el 8080. → `network-policies/`

**D2 · kube-bench.** Ejecuta kube-bench contra el control plane, localiza los FAIL de la
sección 1.2 y corrige `--profiling` en el API server. → `kube-bench/`

**D3 · Verificar binarios.** Comprueba que el `kubelet` del nodo no ha sido manipulado:
```bash
docker exec cks-worker sha512sum /usr/bin/kubelet
# compara con el .sha512 publicado para su versión en dl.k8s.io:
# curl -sL https://dl.k8s.io/v<versión>/bin/linux/amd64/kubelet.sha512
```

## Cluster Hardening

**D4 · RBAC.** Crea la SA `monitor` en `rbac-lab` que solo pueda `get/list/watch` pods.
Verifícalo con `kubectl auth can-i`. → `rbac/`

**D5 · Tokens.** Haz que los pods de `rbac-lab` con la SA `default` no monten token.
```bash
k -n rbac-lab patch sa default -p '{"automountServiceAccountToken": false}'
```

**D6 · Acceso anónimo y autorización.** Comprueba en el manifiesto del API server que
`--anonymous-auth` no permite acceso y que `--authorization-mode` incluye `Node,RBAC`.
Comprueba en el kubelet (`/var/lib/kubelet/config.yaml`) `authentication.anonymous.enabled: false`
y `authorization.mode: Webhook`.

## System Hardening

**D7 · seccomp.** Ejecuta un pod con el perfil `profiles/deny-chmod.json` y demuestra que
`chmod` falla. → `seccomp/`

**D8 · AppArmor.** Carga el perfil `k8s-deny-write` en un nodo y aplícalo a un pod. → `apparmor/`

**D9 · Reducir superficie.** En un nodo: ¿qué servicios escuchan? ¿Sobra alguno?
```bash
docker exec cks-worker sh -c 'ss -tlpn 2>/dev/null || netstat -tlpn'
```

## Minimize Microservice Vulnerabilities

**D10 · PSA.** Pon `psa-lab` en `restricted` y despliega nginx corrigiendo el
securityContext hasta que lo admita. → `pod-security/`

**D11 · Inmutable.** Haz que ese pod tenga el rootfs de solo lectura y que nginx funcione
(montando `emptyDir` donde escribe).

**D12 · Secretos cifrados.** Crea un Secret y demuestra con `etcdctl` que está cifrado en
etcd. → `cluster/README.md`

**D13 · mTLS (plataforma).** Demuestra que el tráfico entre pods de `payments-dev` va por
ztunnel con mTLS. → `../examples/istio/01-verify-mtls.md`

## Supply Chain Security

**D14 · Escaneo.** De estas imágenes, ¿cuáles tienen vulnerabilidades CRITICAL? Elimina
los pods que las usen:
```bash
for i in nginx:1.19 nginx:1.27-alpine busybox:1.36; do echo "== $i"; trivy image -q --severity CRITICAL $i | grep -E 'Total|CRITICAL: [1-9]'; done
```

**D15 · Análisis estático.** Revisa con `trivy config` (o kubesec) un manifiesto y corrige
los problemas HIGH.

**D16 · Firma.** Firma una imagen con cosign y verifica la firma por digest. → `supply-chain/`

**D17 · Registros permitidos.** Crea una política (Kyverno o `ValidatingAdmissionPolicy`)
que solo permita imágenes de `kind-registry:5000`. Pista con VAP nativa (CEL):
```yaml
apiVersion: admissionregistration.k8s.io/v1
kind: ValidatingAdmissionPolicy
metadata: { name: allowed-registries }
spec:
  failurePolicy: Fail
  matchConstraints:
    resourceRules:
      - apiGroups: [""]
        apiVersions: ["v1"]
        operations: ["CREATE", "UPDATE"]
        resources: ["pods"]
  validations:
    - expression: "object.spec.containers.all(c, c.image.startsWith('kind-registry:5000/'))"
      message: "Solo imágenes de kind-registry:5000"
---
apiVersion: admissionregistration.k8s.io/v1
kind: ValidatingAdmissionPolicyBinding
metadata: { name: allowed-registries }
spec:
  policyName: allowed-registries
  validationActions: ["Deny"]
  matchResources:
    namespaceSelector:
      matchLabels: { kubernetes.io/metadata.name: psa-lab }
```

## Monitoring, Logging & Runtime Security

**D18 · Auditoría.** Configura la política para registrar `pods/exec` con nivel `Request`
y encuentra en el log quién hizo un `exec`. → `cluster/`

**D19 · Falco.** Provoca una alerta de "shell en contenedor", encuentra el pod en la salida
de Falco y escálalo a 0. → `runtime/`

**D20 · Sandbox.** Crea una `RuntimeClass` `gvisor` (handler `runsc`) y haz que un pod la use
(en kind no arrancará sin gVisor instalado: el ejercicio es el YAML).

---

## Trucos del examen

- Haz **backup** de cualquier manifiesto de static pod antes de editarlo: `cp kube-apiserver.yaml /tmp/`.
- Si el API server no vuelve tras editarlo: `crictl ps -a | grep apiserver` y `crictl logs <id>`, o `/var/log/pods/`.
- `kubectl explain pod.spec.securityContext --recursive` cuando no recuerdes un campo.
- Lee el **contexto** de cada tarea (`kubectl config use-context …`): es el error más caro.
- Marca las tareas largas y vuelve al final: primero las rápidas.
