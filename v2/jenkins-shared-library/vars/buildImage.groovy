/**
 * Construye y publica una imagen con BuildKit (sin Docker daemon).
 * Requiere el contenedor 'buildkit' en el pod del agente.
 *
 * Producción: BuildKit rootless, Buildah u OpenShift Builds en lugar de privileged.
 */
def call(Map args) {
  String image = "${args.registry}/${args.name}:${args.tag}"
  String context = args.context ?: '.'
  String dockerfile = args.dockerfile ?: '.'
  container('buildkit') {
    sh """
      buildctl-daemonless.sh build \\
        --frontend dockerfile.v0 \\
        --local context=${context} \\
        --local dockerfile=${dockerfile} \\
        --opt build-arg:VERSION=${args.tag} \\
        --output type=image,name=${image},push=true,registry.insecure=true
    """
  }
  return image
}
