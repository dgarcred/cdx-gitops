# kube-bench: auditar el clúster contra el CIS Kubernetes Benchmark

**Qué es:** comprueba la configuración del plano de control, etcd y los nodos (flags, permisos
de ficheros, kubelet) contra el **CIS Kubernetes Benchmark**. Es la herramienta de hardening
de clúster por excelencia y aparece en el CKS.

## Ejecutarlo

```bash
kubectl config use-context kind-cks
kubectl apply -f job-master.yaml -f job-node.yaml
kubectl wait --for=condition=complete job/kube-bench-master job/kube-bench-node --timeout=180s
kubectl logs job/kube-bench-master > master.txt
kubectl logs job/kube-bench-node > node.txt
grep -E '^\[(FAIL|WARN)\]' master.txt | head -30
grep -A3 '== Summary' master.txt
```

## Cómo leer el resultado

```text
[FAIL] 1.2.16 Ensure that the --profiling argument is set to false (Automated)
...
== Remediations master ==
1.2.16 Edit the API server pod specification file /etc/kubernetes/manifests/kube-apiserver.yaml
on the control plane node and set the below parameter.
--profiling=false
```

Cada FAIL trae su **remediación**: el número (1.2.16) es la sección del CIS Benchmark.

## Ejercicio (el más típico del CKS)

1. Crea el clúster **sin endurecer** (`HARDENED=false ../cluster/create-cks-cluster.sh`) y ejecuta kube-bench. Apunta los FAIL de `--profiling`, `--audit-log-*` y `--encryption-provider-config`.
2. Arregla **uno a mano** editando el static pod, como en el examen:
   ```bash
   docker exec -it cks-control-plane bash
   vi /etc/kubernetes/manifests/kube-apiserver.yaml     # añade - --profiling=false
   # espera a que el kubelet reinicie el API server
   crictl ps | grep kube-apiserver
   ```
3. Vuelve a ejecutar kube-bench (`kubectl delete job kube-bench-master` antes): el FAIL pasa a PASS.
4. Recrea el clúster **endurecido** y compara el resumen de FAIL/PASS.
5. Ejecútalo también contra la plataforma (`kind-cdx`) y prioriza: ¿qué arreglarías primero y por qué?

> En kind algunos checks no aplican (los nodos son contenedores, systemd distinto). Lo
> importante es saber **leer el informe, priorizar y remediar**. En OpenShift, el
> equivalente es el **Compliance Operator** (perfiles CIS y otros, con remediaciones automáticas).
