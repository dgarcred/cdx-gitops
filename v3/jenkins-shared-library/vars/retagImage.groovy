/**
 * Añade una etiqueta a una imagen YA EXISTENTE sin recompilar ni descargarla:
 * copia el manifiesto con la API del registro (OCI Distribution).
 * La firma de cosign está ligada al DIGEST, así que sigue siendo válida.
 *
 * Devuelve el digest de la imagen. Falla si la etiqueta de origen no existe
 * (p. ej. se etiquetó una release en un commit que nunca pasó por main).
 */
def call(Map args) {
  String api = "http://${args.registry}/v2/${args.name}/manifests"
  String accept = 'application/vnd.oci.image.index.v1+json,application/vnd.oci.image.manifest.v1+json,application/vnd.docker.distribution.manifest.list.v2+json,application/vnd.docker.distribution.manifest.v2+json'
  container('curl') {
    String digest = sh(returnStdout: true, script: """
      set -e
      code=\$(curl -s -o /tmp/manifest.json -w '%{http_code}' -H 'Accept: ${accept}' -D /tmp/headers ${api}/${args.from})
      if [ "\$code" != "200" ]; then
        echo "No existe ${args.name}:${args.from} en el registro. ¿Se construyó este commit en main?" >&2; exit 1
      fi
      ctype=\$(grep -i '^content-type:' /tmp/headers | cut -d' ' -f2 | tr -d '\\r')
      curl -sf -X PUT -H "Content-Type: \$ctype" --data-binary @/tmp/manifest.json ${api}/${args.to} > /dev/null
      grep -i '^docker-content-digest:' /tmp/headers | cut -d' ' -f2 | tr -d '\\r'
    """).trim()
    echo "Etiquetado ${args.name}:${args.from} → ${args.to} (${digest})"
    return digest
  }
}
