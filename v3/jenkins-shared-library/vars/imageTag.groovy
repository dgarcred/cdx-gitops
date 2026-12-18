/**
 * Etiquetas de imagen:
 *   - versión del build:  <versión base>.<nº build>-<sha corto>   p. ej. 1.0.42-3f9c2ab
 *   - alias por commit:   sha-<sha corto>                          p. ej. sha-3f9c2ab
 * El alias permite, al etiquetar una release en Git, ENCONTRAR la imagen ya construida
 * y promocionarla sin recompilar (build once, deploy many).
 */
def call(String baseVersion = '1.0') {
  return "${baseVersion}.${env.BUILD_NUMBER}-${shortSha()}"
}

def shortSha() {
  return (env.GIT_COMMIT ?: 'nosha').take(7)
}

def commitAlias() {
  return "sha-${shortSha()}"
}
