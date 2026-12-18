/**
 * DevSecOps · Escaneo de la imagen construida (Trivy). Quality gate: falla si hay
 * vulnerabilidades de la severidad indicada que tengan solución (--ignore-unfixed).
 * Escanea por DIGEST: lo que se escanea es exactamente lo que se firmará y desplegará.
 */
def call(Map args) {
  String severity = args.severity ?: 'CRITICAL'
  container('trivy') {
    sh """
      trivy image --insecure --quiet --format json --output trivy-report.json ${args.ref}
      trivy image --insecure --quiet --ignore-unfixed --severity ${severity} --exit-code 1 ${args.ref}
    """
  }
  archiveArtifacts artifacts: 'trivy-report.json', allowEmptyArchive: true
}
