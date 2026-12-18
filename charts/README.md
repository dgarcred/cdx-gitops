# Charts

```text
charts/
├── libs/                      ← library charts: no despliegan nada, solo aportan plantillas
│   ├── cdx-common/            ← nombres, etiquetas, imagen, perfiles de tamaño, validaciones
│   └── cdx-workloads/         ← objetos Kubernetes estándar (Deployment, Service, HTTPRoute,
│                                ExternalSecret, PDB, HPA, CronJob...). Depende de cdx-common.
└── golden-paths/              ← charts "arquetipo": lo que usan los servicios
    ├── web-service/           ← API/servicio HTTP expuesto por el Gateway
    ├── worker/                ← consumidor en segundo plano (Kafka, colas), sin Service
    └── cronjob/               ← proceso programado (batch)
```

Lee [`docs/04-golden-paths-helm.md`](../docs/04-golden-paths-helm.md) para el porqué del diseño.

Comandos habituales:

```bash
../scripts/build-chart-deps.sh                     # construir dependencias (tras tocar las libs)
helm lint golden-paths/web-service -f golden-paths/web-service/ci/test-values.yaml
helm unittest golden-paths/web-service             # plugin helm-unittest
../scripts/render.sh dev demo-app                  # renderizar un servicio real
```
