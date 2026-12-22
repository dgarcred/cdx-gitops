#!/usr/bin/env bash
# Crea el clúster kind "cdx" con un registro local.
# Nombre ÚNICO de la imagen en toda la plataforma: kind-registry:5000/<app>
#   - pods (BuildKit, Kyverno, cosign) lo resuelven por la red Docker "kind"
#   - nodos (containerd) tienen una entrada en certs.d para usarlo por HTTP
#   - desde tu máquina: localhost:5001 (mismo registro)
# Usar el mismo nombre en todas partes es imprescindible para verificar firmas
# (Kyverno verifyImages necesita poder descargar la imagen y su firma).
# Idempotente: si ya existe, no hace nada.
set -euo pipefail
CLUSTER=cdx

if ! docker inspect kind-registry >/dev/null 2>&1; then
  docker run -d --restart=always -p 127.0.0.1:5001:5000 --network bridge --name kind-registry registry:2
fi

if ! grep -qx "$CLUSTER" < <(kind get clusters); then
  cat <<KIND | kind create cluster --name "$CLUSTER" --config=-
kind: Cluster
apiVersion: kind.x-k8s.io/v1alpha4
containerdConfigPatches:
- |-
  [plugins."io.containerd.grpc.v1.cri".registry]
    config_path = "/etc/containerd/certs.d"
nodes:
- role: control-plane
- role: worker
- role: worker
KIND
fi

for node in $(kind get nodes --name "$CLUSTER"); do
  for reg in localhost:5001 kind-registry:5000; do
    docker exec "$node" mkdir -p "/etc/containerd/certs.d/$reg"
    printf '[host."http://kind-registry:5000"]\n  capabilities = ["pull", "resolve"]\n' \
      | docker exec -i "$node" cp /dev/stdin "/etc/containerd/certs.d/$reg/hosts.toml"
  done
done

docker network connect kind kind-registry 2>/dev/null || true
kubectl cluster-info --context "kind-$CLUSTER"
echo "✔ Clúster listo"
