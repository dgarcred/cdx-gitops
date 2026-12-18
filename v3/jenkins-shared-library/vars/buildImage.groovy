/**
 * Construye y publica una imagen con BuildKit (sin Docker daemon).
 * Publica DOS etiquetas (versión y alias por commit) y devuelve el DIGEST:
 * a partir de aquí todo (escaneo, firma, despliegue) usa repo@sha256:…, inmutable.
 *
 * Devuelve: [repository:, tag:, digest:, ref: 'repo@sha256:…']
 * Producción: BuildKit rootless, Buildah u OpenShift Builds en lugar de privileged.
 */
def call(Map args) {
  String repo = "${args.registry}/${args.name}"
  List tags = [args.tag] + (args.extraTags ?: [])
  String names = tags.collect { "${repo}:${it}" }.join(',')
  container('buildkit') {
    sh """
      buildctl-daemonless.sh build \\
        --frontend dockerfile.v0 \\
        --local context=${args.context ?: '.'} \\
        --local dockerfile=${args.dockerfile ?: '.'} \\
        --opt build-arg:VERSION=${args.tag} \\
        --opt label:org.opencontainers.image.revision=${env.GIT_COMMIT} \\
        --output 'type=image,"name=${names}",push=true,registry.insecure=true' \\
        --metadata-file buildkit-metadata.json
    """
    String digest = sh(script: "grep -o '\"containerimage.digest\": *\"sha256:[a-f0-9]*\"' buildkit-metadata.json | grep -o 'sha256:[a-f0-9]*'",
                       returnStdout: true).trim()
    if (!digest) { error('No se pudo obtener el digest de la imagen') }
    echo "Imagen publicada: ${repo}:${args.tag} (${digest})"
    return [repository: repo, tag: args.tag, digest: digest, ref: "${repo}@${digest}"]
  }
}
