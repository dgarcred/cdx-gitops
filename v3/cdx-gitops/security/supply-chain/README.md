# Cadena de suministro (supply chain)

Todo esto está automatizado en el pipeline (`javaServicePipeline`), pero practícalo **a
mano en tu máquina**: es rápido y es lo que te harán explicar.

Herramientas: `trivy`, `cosign`, `hadolint`, `gitleaks` (todas tienen binario o imagen Docker).

```bash
IMG=localhost:5001/demo-lab

# 0. Una imagen de prueba en el registro local
docker pull nginx:1.25 && docker tag nginx:1.25 $IMG:1.0 && docker push $IMG:1.0
DIGEST=$(docker inspect --format='{{index .RepoDigests 0}}' $IMG:1.0 | cut -d@ -f2)

# 1. Vulnerabilidades (imagen antigua → muchas)
trivy image --severity HIGH,CRITICAL --ignore-unfixed $IMG:1.0
trivy image --severity CRITICAL --exit-code 1 $IMG:1.0; echo "quality gate: $?"

# 2. Malas configuraciones en manifiestos y Dockerfile
trivy config ../pod-security/                 # el pod endurecido: casi limpio
trivy config ../../charts/golden-paths/web-service   # o el render: ../../scripts/render.sh dev demo-app > /tmp/r.yaml && trivy config /tmp/r.yaml
docker run --rm -i hadolint/hadolint < ../../../demo-app/Dockerfile

# 3. SBOM (CycloneDX) y buscar un componente
trivy image --format cyclonedx --output sbom.json $IMG:1.0
jq -r '.components[] | select(.name=="openssl") | "\(.name) \(.version)"' sbom.json
trivy sbom sbom.json                          # escanear un SBOM sin la imagen

# 4. Firmar y verificar (por DIGEST)
COSIGN_PASSWORD=lab cosign generate-key-pair
COSIGN_PASSWORD=lab cosign sign --key cosign.key --tlog-upload=false --allow-http-registry --allow-insecure-registry $IMG@$DIGEST
cosign verify --key cosign.pub --insecure-ignore-tlog --allow-http-registry --allow-insecure-registry $IMG@$DIGEST
cosign tree --allow-http-registry --allow-insecure-registry $IMG@$DIGEST   # firma y atestaciones colgadas de la imagen

# 5. Atestar el SBOM
COSIGN_PASSWORD=lab cosign attest --key cosign.key --type cyclonedx --predicate sbom.json \
  --tlog-upload=false --allow-http-registry --allow-insecure-registry $IMG@$DIGEST

# 6. Secretos en un repo
gitleaks detect --source ../../ --redact
```

## Admisión: solo imágenes firmadas

`verify-images.yaml` es la política de Kyverno que rechaza imágenes de nuestro registro
sin firma o sin SBOM. Instrucciones dentro del fichero (pegar `cosign.pub`, Audit → Enforce).

> **Por qué por digest y no por etiqueta:** la etiqueta `1.0` se puede sobrescribir en el
> registro; `sha256:…` identifica el contenido exacto. La firma de cosign va ligada al
> digest, y el golden path despliega `repo:tag@sha256:…`.

## Marcos de referencia

- **SLSA** (Supply-chain Levels for Software Artifacts): niveles de garantía del proceso de build (procedencia, build aislado, firmado).
- **OWASP Top 10 CI/CD Security Risks**: control de flujo insuficiente, credenciales del pipeline, ejecución de pipeline envenenado (PPE), dependencias…
- **OpenSSF Scorecard**: puntuación automática de buenas prácticas de un repositorio.
