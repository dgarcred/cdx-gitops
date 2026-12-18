/**
 * DevSecOps · SBOM (Software Bill of Materials) en formato CycloneDX.
 * Inventario de todo lo que contiene la imagen: permite responder en minutos a
 * "¿estamos afectados por la CVE X?" sin reescanear todo.
 */
def call(Map args) {
  container('trivy') {
    sh "trivy image --insecure --quiet --format cyclonedx --output sbom.cdx.json ${args.ref}"
  }
  archiveArtifacts artifacts: 'sbom.cdx.json'
}
