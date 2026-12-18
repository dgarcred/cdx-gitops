/**
 * Etiqueta de imagen inmutable y trazable: <versión base>.<nº build>-<sha corto>
 *   p. ej. 1.0.42-3f9c2ab  → qué build y qué commit, sin ambigüedad.
 * En una etiqueta de Git (release) se usa la propia versión: v1.4.0 → 1.4.0
 */
def call(String baseVersion = '1.0') {
  if (env.TAG_NAME) {
    return env.TAG_NAME.replaceFirst(/^v/, '')
  }
  def sha = (env.GIT_COMMIT ?: 'nosha').take(7)
  return "${baseVersion}.${env.BUILD_NUMBER}-${sha}"
}
