# jenkins-shared-library (cdx-lib)

Librería compartida de Jenkins de la plataforma CDX. Estandariza **cómo se construye,
valida y entrega** cada tipo de software. Los equipos no escriben pipelines: los
**declaran** en un `Jenkinsfile` de pocas líneas.

```text
vars/                         ← lo que ven los Jenkinsfile (variables globales)
│  ── Plantillas de pipeline (un "golden path" de CI por tipo de software) ──
├── javaServicePipeline.groovy    microservicio Java/Spring → imagen → GitOps dev
├── frontendPipeline.groovy       frontend Angular → imagen nginx → GitOps dev
├── mavenLibraryPipeline.groovy   librería Java → artefacto versionado (Nexus)
├── chartPipeline.groovy          CI del repo GitOps: lint, tests, schemas, políticas
├── promotePipeline.groovy        promoción entre entornos por Pull Request
│  ── Pasos reutilizables (bloques de construcción) ──
├── secretScan.groovy             gitleaks: secretos en el código y en el historial
├── lintDockerfile.groovy         hadolint
├── dependencyScan.groovy         trivy fs (SCA) + trivy config (IaC/Dockerfile)
├── buildImage.groovy             BuildKit sin Docker daemon; devuelve el DIGEST
├── scanImage.groovy              Trivy por digest con quality gate
├── sbom.groovy                   SBOM CycloneDX
├── cosign.groovy                 firma, atestación del SBOM y verificación
├── retagImage.groovy             nueva etiqueta sin recompilar (API del registro)
├── gitopsUpdate.groovy           cambia versión + digest en cdx-gitops (commit o PR)
└── imageTag.groovy               etiqueta <versión>.<build>-<sha> y alias sha-<sha>
src/com/cdx/pipeline/
└── Defaults.groovy               configuración por defecto + merge con la del servicio
resources/podTemplates/           ← pods efímeros de build por tecnología
examples/                         ← Jenkinsfiles de ejemplo para cada caso de negocio
```

**Versionado de la librería:** los Jenkinsfile usan `@Library('cdx-lib') _` (rama `main`)
o fijan una versión `@Library('cdx-lib@v1.2.0') _`. Cambios incompatibles → nueva versión
mayor y periodo de convivencia. Ver `docs/07-ci-jenkins.md` en cdx-gitops.
