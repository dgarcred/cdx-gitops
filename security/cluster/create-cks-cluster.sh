#!/usr/bin/env bash
# Clúster "cks": un segundo clúster kind, PEQUEÑO e independiente de la plataforma, para
# practicar hardening como en el examen CKS. Lo puedes romper y recrear en 1 minuto.
#
# Ya viene endurecido en tres puntos que pide el CKS (y que kube-bench revisa):
#   1. Auditoría del API server (audit-policy.yaml)
#   2. Cifrado de Secrets en etcd (EncryptionConfiguration, aescbc)
#   3. profiling desactivado en API server, controller-manager y scheduler
#
# Crear el clúster "sin endurecer" para comparar con kube-bench: HARDENED=false ./create-cks-cluster.sh
set -euo pipefail
cd "$(dirname "$0")"
GEN="$PWD/generated"; mkdir -p "$GEN"
HARDENED=${HARDENED:-true}

# Clave de cifrado de etcd (32 bytes aleatorios). NUNCA a Git (generated/ está en .gitignore)
if [ ! -f "$GEN/encryption-config.yaml" ]; then
  KEY=$(head -c 32 /dev/urandom | base64)
  sed "s|__KEY__|$KEY|" encryption-config.tpl.yaml > "$GEN/encryption-config.yaml"
fi
cp audit-policy.yaml "$GEN/audit-policy.yaml"

if [ "$HARDENED" = "true" ]; then
cat > "$GEN/kind.yaml" <<KIND
kind: Cluster
apiVersion: kind.x-k8s.io/v1alpha4
name: cks
nodes:
- role: control-plane
  extraMounts:
  - hostPath: $GEN
    containerPath: /etc/kubernetes/cks
    readOnly: true
  kubeadmConfigPatches:
  # Si tu versión de kind genera kubeadm v1beta4, extraArgs es una LISTA:
  #   extraArgs:
  #   - name: audit-policy-file
  #     value: /etc/kubernetes/cks/audit-policy.yaml
  - |
    kind: ClusterConfiguration
    apiServer:
      extraArgs:
        audit-policy-file: /etc/kubernetes/cks/audit-policy.yaml
        audit-log-path: /var/log/kubernetes/audit/audit.log
        audit-log-maxage: "7"
        audit-log-maxbackup: "3"
        audit-log-maxsize: "50"
        encryption-provider-config: /etc/kubernetes/cks/encryption-config.yaml
        profiling: "false"
      extraVolumes:
      - name: cks-config
        hostPath: /etc/kubernetes/cks
        mountPath: /etc/kubernetes/cks
        readOnly: true
        pathType: Directory
      - name: audit-logs
        hostPath: /var/log/kubernetes/audit
        mountPath: /var/log/kubernetes/audit
        readOnly: false
        pathType: DirectoryOrCreate
    controllerManager:
      extraArgs:
        profiling: "false"
    scheduler:
      extraArgs:
        profiling: "false"
- role: worker
KIND
else
cat > "$GEN/kind.yaml" <<KIND
kind: Cluster
apiVersion: kind.x-k8s.io/v1alpha4
name: cks
nodes:
- role: control-plane
- role: worker
KIND
fi

kind create cluster --config "$GEN/kind.yaml"
kubectl config use-context kind-cks
echo "✔ Clúster cks listo (hardened=$HARDENED). Contexto: kind-cks"
echo "  Vuelve a la plataforma con: kubectl config use-context kind-cdx"
