/**
 * DevSecOps · Detección de secretos en el código y en TODO el historial de Git (gitleaks).
 * Primer control del pipeline. Un secreto filtrado hay que ROTARLO, no solo borrarlo:
 * sigue en el historial.
 */
def call() {
  container('gitleaks') {
    sh '''
      git config --global --add safe.directory "$PWD"
      gitleaks detect --source . --redact --no-banner \
        --report-format sarif --report-path gitleaks.sarif --exit-code 1
    '''
  }
  archiveArtifacts artifacts: 'gitleaks.sarif', allowEmptyArchive: true
}
