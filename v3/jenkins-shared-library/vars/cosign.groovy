/**
 * Utilidades de cosign (Sigstore). La imagen oficial de cosign no tiene shell,
 * así que se descarga el binario en el contenedor 'trivy' (alpine).
 * Producción: una imagen de herramientas propia con versiones fijadas.
 *
 * Laboratorio sin Rekor (log público de transparencia): --tlog-upload=false al firmar
 * e ignorar el tlog al verificar. Producción: Rekor público o privado.
 */
def install(String version) {
  sh """
    if [ ! -x /tmp/cosign ]; then
      ARCH=\$(uname -m); case "\$ARCH" in x86_64) ARCH=amd64;; aarch64|arm64) ARCH=arm64;; esac
      wget -qO /tmp/cosign "https://github.com/sigstore/cosign/releases/download/${version}/cosign-linux-\$ARCH"
      chmod +x /tmp/cosign
    fi
  """
}

/** Firma la imagen (por digest) y adjunta el SBOM como atestación firmada. */
def signAndAttest(Map cfg, String ref, String sbomFile = 'sbom.cdx.json') {
  container('trivy') {
    install(cfg.cosignVersion)
    withCredentials([string(credentialsId: cfg.cosignKey, variable: 'COSIGN_PRIVATE_KEY'),
                     string(credentialsId: cfg.cosignPassword, variable: 'COSIGN_PASSWORD')]) {
      sh """
        /tmp/cosign sign --yes --key env://COSIGN_PRIVATE_KEY \\
          --allow-insecure-registry --allow-http-registry --tlog-upload=false ${ref}
        if [ -f ${sbomFile} ]; then
          /tmp/cosign attest --yes --key env://COSIGN_PRIVATE_KEY --type cyclonedx --predicate ${sbomFile} \\
            --allow-insecure-registry --allow-http-registry --tlog-upload=false ${ref}
        fi
      """
    }
  }
}

/** Verifica la firma: nada sin firmar se promociona. */
def verify(Map cfg, String ref) {
  container('trivy') {
    install(cfg.cosignVersion)
    withCredentials([string(credentialsId: cfg.cosignPublicKey, variable: 'COSIGN_PUBLIC_KEY')]) {
      sh """
        /tmp/cosign verify --key env://COSIGN_PUBLIC_KEY \\
          --allow-insecure-registry --allow-http-registry --insecure-ignore-tlog=true ${ref} > /dev/null
        echo "✔ Firma válida: ${ref}"
      """
    }
  }
}
