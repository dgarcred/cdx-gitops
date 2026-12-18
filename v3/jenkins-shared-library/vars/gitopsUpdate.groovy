/**
 * Actualiza la imagen de un servicio en el repositorio GitOps (cdx-gitops).
 *
 *   mode 'commit' → commit directo a main          (dev: despliegue continuo)
 *   mode 'pr'     → rama promote/<app>-<entorno> + Pull Request (pre/pro: revisión humana)
 *
 * La rama de promoción tiene nombre FIJO y se reescribe (force push): si ya hay una PR
 * abierta para ese servicio y entorno, se ACTUALIZA en vez de crear otra. Así nunca hay
 * diez PRs pendientes a pre, solo una con la última versión candidata.
 *
 * Jenkins NUNCA despliega en el clúster: cambia Git y Argo CD reconcilia.
 */
def call(Map args) {
  String envName = args.environment
  String file = "envs/${envName}/${args.appName}/values.yaml"
  String mode = args.mode ?: 'commit'
  String branch = mode == 'pr' ? "promote/${args.appName}-${envName}" : 'main'
  String message = "deploy(${args.appName}): ${envName} -> ${args.tag}"
  String digestExpr = args.digest ? " | .image.digest = \"${args.digest}\"" : ''
  boolean changed = true

  withCredentials([usernamePassword(credentialsId: args.credentials,
                                    usernameVariable: 'GIT_USER',
                                    passwordVariable: 'GIT_TOKEN')]) {
    // Secretos solo como variables de shell (\$): Groovy no los interpola ni aparecen en el log
    container('git') {
      sh """
        rm -rf gitops && git clone --depth 1 https://\${GIT_USER}:\${GIT_TOKEN}@${args.configRepo} gitops
        cd gitops
        git config user.email "jenkins@cdx.local"
        git config user.name "Jenkins CDX"
        if [ "${branch}" != "main" ]; then git checkout -B "${branch}"; fi
      """
    }
    container('yq') {
      sh """
        cd gitops
        test -f ${file} || { echo "No existe ${file}: ¿está el servicio dado de alta en el catálogo?"; exit 1; }
        yq -i '.image.repository = "${args.repository}" | .image.tag = "${args.tag}"${digestExpr}' ${file}
      """
    }
    container('git') {
      int rc = sh(returnStatus: true, script: """
        cd gitops
        git add ${file}
        git diff --cached --quiet && exit 3
        git commit -m "${message}" -m "Build: ${env.BUILD_URL}"
        if [ "${branch}" = "main" ]; then git push origin main; else git push --force origin "${branch}"; fi
      """)
      if (rc == 3) { echo "Sin cambios: ${envName} ya está en ${args.tag}"; changed = false }
      else if (rc != 0) { error("Fallo al actualizar ${file}") }
    }
    if (mode == 'pr' && changed) {
      String repoPath = args.configRepo.replaceFirst(/^github\.com\//, '').replaceFirst(/\.git$/, '')
      container('curl') {
        sh """
          code=\$(curl -s -o /tmp/pr.json -w '%{http_code}' -X POST \\
            -H "Authorization: Bearer \${GIT_TOKEN}" -H "Accept: application/vnd.github+json" \\
            https://api.github.com/repos/${repoPath}/pulls \\
            -d '{"title":"${message}","head":"${branch}","base":"main","body":"Promoción automática de **${args.appName}** a **${envName}**.\\n\\n- Imagen: `${args.repository}:${args.tag}`\\n- Digest: `${args.digest ?: 'n/a'}`\\n- Build: ${env.BUILD_URL}"}')
          case "\$code" in
            201) echo "✔ PR creada: \$(grep -o '"html_url": *"[^"]*/pull/[0-9]*"' /tmp/pr.json | head -1)";;
            422) echo "↻ Ya había una PR abierta desde ${branch}: actualizada con ${args.tag}";;
            *)   echo "✘ GitHub respondió \$code"; cat /tmp/pr.json; exit 1;;
          esac
        """
      }
    }
  }
}
