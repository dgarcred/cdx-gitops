/**
 * DevSecOps · SCA e IaC antes de construir nada:
 *   - trivy fs:     vulnerabilidades en dependencias declaradas (pom.xml, package-lock.json…)
 *   - trivy config: malas configuraciones en Dockerfile, manifiestos, Terraform
 */
def call(String severity = 'CRITICAL') {
  container('trivy') {
    sh """
      trivy fs --scanners vuln --severity ${severity} --ignore-unfixed --exit-code 1 --quiet .
      trivy config --severity HIGH,CRITICAL --exit-code 1 --quiet .
    """
  }
}
