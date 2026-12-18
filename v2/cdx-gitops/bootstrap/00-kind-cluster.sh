#!/usr/bin/env bash
# Crea el clúster kind "cdx" con un registro local (localhost:5001 desde tu máquina,
# kind-registry:5000 desde los pods). Idempotente: si ya existe, no hace nada.
set -euo pipefail
CLUSTER=cdx

if ! docker inspect kind-registry >/dev/null 2>&1; then
  docker run -d --restart=always -p 127.0.0.1:5001:5000 --network bridge --name kind-registry registry:2
fi

if ! kind get clusters | grep -qx "$CLUSTER"; then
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
  docker exec "$node" mkdir -p /etc/containerd/certs.d/localhost:5001
  echo '[host."http://kind-registry:5000"]' | docker exec -i "$node" cp /dev/stdin /etc/containerd/certs.d/localhost:5001/hosts.toml
done

docker network connect kind kind-registry 2>/dev/null || true
kubectl cluster-info --context "kind-$CLUSTER"
echo "✔ Clúster listo"
