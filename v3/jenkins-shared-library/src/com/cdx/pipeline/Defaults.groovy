package com.cdx.pipeline

/**
 * Valores por defecto de los pipelines de la plataforma.
 * Ejemplo de uso de src/: clases Groovy normales, testeables, que importan los vars/.
 */
class Defaults implements Serializable {

  static final Map COMMON = [
    registryPush     : 'kind-registry:5000',  // mismo nombre en todas partes (pods, nodos, Kyverno)
    registryPull     : 'kind-registry:5000',
    configRepo       : 'github.com/CHANGE_ME/cdx-gitops.git',
    gitCredentials   : 'github-pat',
    mainBranch       : 'main',
    deployEnv        : 'dev',
    timeoutMinutes   : 30,
    // Promoción
    autoPromoteToPre : true,      // tras desplegar en dev, abrir (o actualizar) la PR a pre
    releaseEnv       : 'pro',     // una etiqueta vX.Y.Z abre la PR a este entorno
    // DevSecOps: cada control se puede desactivar por servicio, pero el defecto es "todo activo"
    secretScan       : true,      // gitleaks
    dockerfileLint   : true,      // hadolint
    dependencyScan   : true,      // trivy fs (SCA) + trivy config (IaC/Dockerfile)
    scanSeverity     : 'CRITICAL',
    sbom             : true,      // CycloneDX con trivy
    sign             : true,      // cosign sign + attest (SBOM)
    cosignKey        : 'cosign-key',
    cosignPassword   : 'cosign-password',
    cosignPublicKey  : 'cosign-public-key',
    cosignVersion    : 'v2.4.1',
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
