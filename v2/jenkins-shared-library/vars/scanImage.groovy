/**
 * Escanea una imagen con Trivy. Quality gate: falla si hay vulnerabilidades
 * de la severidad indicada que tengan solución (--ignore-unfixed).
 * Deja el informe JSON como artefacto del build.
 */
def call(Map args) {
  String severity = args.severity ?: 'CRITICAL'
  container('trivy') {
    sh """
      trivy image --insecure --quiet --format json --output trivy-report.json ${args.image}
      trivy image --insecure --quiet --ignore-unfixed --severity ${severity} --exit-code 1 ${args.image}
    """
  }
  archiveArtifacts artifacts: 'trivy-report.json', allowEmptyArchive: true
}
