#!/usr/bin/env bash
# Construye las dependencias de los charts en orden (libs → golden paths) y deja
# los .tgz "vendorizados" en charts/*/charts/, que SÍ se suben a Git: así Argo CD
# no necesita resolver dependencias file:// al renderizar.
set -euo pipefail
cd "$(dirname "$0")/../charts"
helm dependency update libs/cdx-workloads
for c in golden-paths/*/; do helm dependency update "$c"; done
echo "✔ Dependencias construidas"
