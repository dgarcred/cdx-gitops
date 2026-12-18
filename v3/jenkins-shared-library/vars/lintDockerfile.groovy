/**
 * DevSecOps · Buenas prácticas del Dockerfile (hadolint): usuario no root,
 * versiones fijadas, sin ADD remotos, sin sudo, limpieza de cachés…
 */
def call(String dockerfile = 'Dockerfile') {
  container('hadolint') {
    sh "hadolint --failure-threshold error ${dockerfile}"
  }
}
