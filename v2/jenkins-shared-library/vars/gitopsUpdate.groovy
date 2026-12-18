/**
 * Actualiza la imagen de un servicio en el repositorio GitOps.
 *   mode: 'commit' → commit directo a main (dev: despliegue continuo)
 *         'pr'     → rama + Pull Request (pre/pro: revisión humana)
 *
 * Jenkins NUNCA despliega en el clúster: cambia Git y Argo CD reconcilia.
 */
def call(Map args) {
  String env_ = args.environment
  String file = "envs/${env_}/${args.appName}/values.yaml"
  String mode = args.mode ?: 'commit'
  String branch = mode == 'pr' ? "promote/${args.appName}-${env_}-${args.tag}" : 'main'
  String message = "deploy(${args.appName}): ${env_} -> ${args.tag}"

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
        [ "${branch}" != "main" ] && git checkout -b "${branch}" || true
      """
    }
    container('yq') {
      sh """
        cd gitops
        test -f ${file} || { echo "No existe ${file}: ¿está el servicio dado de alta en el catálogo?"; exit 1; }
        yq -i '.image.repository = "${args.repository}" | .image.tag = "${args.tag}"' ${file}
      """
    }
    container('git') {
      sh """
        cd gitops
        git add ${file}
        git diff --cached --quiet && { echo "Sin cambios: ${env_} ya está en ${args.tag}"; exit 0; }
        git commit -m "${message}"
        git push origin "${branch}"
      """
    }
    if (mode == 'pr') {
      container('curl') {
        String repoPath = args.configRepo.replaceFirst(/^github\.com\//, '').replaceFirst(/\.git$/, '')
        sh """
          curl -sf -X POST -H "Authorization: Bearer \${GIT_TOKEN}" -H "Accept: application/vnd.github+json" \\
            https://api.github.com/repos/${repoPath}/pulls \\
            -d '{"title":"${message}","head":"${branch}","base":"main","body":"PR creada por Jenkins (${env.BUILD_URL})"}' \\
            | grep -o '"html_url": *"[^"]*pull[^"]*"' | head -1 || echo "Crea la PR a mano: https://github.com/${repoPath}/compare/${branch}"
        """
      }
    }
  }
}
