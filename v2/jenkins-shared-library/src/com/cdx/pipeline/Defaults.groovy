package com.cdx.pipeline

/**
 * Valores por defecto de los pipelines de la plataforma.
 * Ejemplo de uso de src/: clases Groovy normales, testeables, que importan los vars/.
 */
class Defaults implements Serializable {

  static final Map COMMON = [
    registryPush : 'kind-registry:5000',   // cómo ven el registro los pods de build
    registryPull : 'localhost:5001',       // cómo lo ven los nodos (va en los values)
    configRepo   : 'github.com/CHANGE_ME/cdx-gitops.git',
    gitCredentials: 'github-pat',
    mainBranch   : 'main',
    scanSeverity : 'CRITICAL',
    deployEnv    : 'dev',
    timeoutMinutes: 30,
  ]

  /** Devuelve los defaults sobrescritos por la configuración del servicio. */
  static Map merge(Map cfg) {
    Map result = [:]
    result.putAll(COMMON)
    result.putAll(cfg ?: [:])
    if (!result.appName) {
      throw new IllegalArgumentException("cdx-lib: 'appName' es obligatorio")
    }
    return result
  }
}
