/**
 * CI del repositorio GitOps (cdx-gitops). "Shift left": cualquier error de un chart,
 * de unos values, de una política o de una promoción se detecta en la PR, no en el clúster.
 * Su resultado es un "status check" OBLIGATORIO en GitHub para poder hacer merge.
 *
 *   1. Herramientas              → yq en el contenedor de chart-testing
 *   2. Secretos                  → gitleaks (nunca un secreto en el repo de configuración)
 *   3. YAML lint
 *   4. Orden de promoción        → una versión no llega a pre/pro sin pasar por el entorno anterior
 *   5. Dependencias de charts    → libs → golden paths
 *   6. helm lint (chart-testing) → cada chart con sus ci/*-values.yaml
 *   7. helm unittest             → contrato de los golden paths
 *   8. Render de TODOS los servicios de envs/ (como Argo CD)
 *   9. En paralelo: kubeconform (schemas) · Kyverno CLI (políticas) · Trivy config (hardening)
 *  10. Release de golden paths   → en main, etiqueta git <chart>-v<versión> si es nueva
 */
def call(Map cfg = [:]) {
  pipeline {
    agent {
      kubernetes {
        yaml libraryResource('podTemplates/helm.yaml')
        defaultContainer 'ct'
      }
    }
    options {
      timeout(time: 20, unit: 'MINUTES')
      timestamps()
      disableConcurrentBuilds(abortPrevious: true)
    }
    environment {
      KUBERNETES_VERSION = "${cfg.kubernetesVersion ?: '1.31.0'}"
      KYVERNO_VERSION = "${cfg.kyvernoVersion ?: 'v1.13.2'}"
      YQ_VERSION = "${cfg.yqVersion ?: 'v4.44.5'}"
    }
    stages {
      stage('Tools') {
        steps {
          sh '''
            ARCH=$(uname -m); case "$ARCH" in x86_64) ARCH=amd64;; aarch64|arm64) ARCH=arm64;; esac
            command -v yq >/dev/null || { curl -sSL -o /usr/local/bin/yq "https://github.com/mikefarah/yq/releases/download/${YQ_VERSION}/yq_linux_${ARCH}" && chmod +x /usr/local/bin/yq; }
            git config --global --add safe.directory "$PWD"
            yq --version; helm version --short
          '''
        }
      }
      stage('Secrets scan') {
        steps {
          container('gitleaks') {
            sh '''
              git config --global --add safe.directory "$PWD"
              gitleaks detect --source . --redact --no-banner --exit-code 1
            '''
          }
        }
      }
      stage('YAML lint') {
        steps { sh 'yamllint -c .yamllint .' }
      }
      stage('Promotion order') {
        when { changeRequest() }
        steps { sh "./scripts/check-promotion-order.sh origin/${env.CHANGE_TARGET}" }
      }
      stage('Chart dependencies') {
        steps { sh './scripts/build-chart-deps.sh' }
      }
      stage('Helm lint') {
        steps { sh 'ct lint --config ci/ct.yaml --all' }
      }
      stage('Unit tests') {
        steps {
          sh '''
            helm plugin list | grep -q unittest || helm plugin install https://github.com/helm-unittest/helm-unittest
            for c in charts/golden-paths/*/; do
              [ -d "$c/tests" ] && helm unittest "$c"
            done
          '''
        }
      }
      stage('Render services') {
        steps {
          sh './scripts/render-all.sh rendered'
          archiveArtifacts artifacts: 'rendered/**/*.yaml'
        }
      }
      stage('Validate') {
        parallel {
          stage('Schemas (kubeconform)') {
            steps {
              container('kubeconform') {
                sh '''
                  /kubeconform -strict -summary -kubernetes-version "$KUBERNETES_VERSION" \
                    -schema-location default \
                    -schema-location 'https://raw.githubusercontent.com/datreeio/CRDs-catalog/main/{{.Group}}/{{.ResourceKind}}_{{.ResourceAPIVersion}}.json' \
                    rendered/
                '''
              }
            }
          }
          stage('Policies (Kyverno)') {
            steps {
              container('kubeconform') {
                sh '''
                  ARCH=$(uname -m); case "$ARCH" in aarch64|arm64) KARCH=arm64;; *) KARCH=x86_64;; esac
                  wget -qO- "https://github.com/kyverno/kyverno/releases/download/${KYVERNO_VERSION}/kyverno-cli_${KYVERNO_VERSION}_linux_${KARCH}.tar.gz" | tar -xz -C /tmp kyverno
                  /tmp/kyverno apply platform/manifests/kyverno-policies/ \
                    --resource rendered/ \
                    --values-file ci/kyverno-values.yaml \
                    --audit-warn
                '''
              }
            }
          }
          stage('Hardening (Trivy config)') {
            steps {
              container('trivy') {
                // Misconfiguraciones (KSV: privilegios, capabilities, recursos, red...)
                sh 'trivy config --severity HIGH,CRITICAL --exit-code 1 --quiet rendered/'
              }
            }
          }
        }
      }
      stage('Release golden paths') {
        when { branch 'main' }
        steps {
          withCredentials([usernamePassword(credentialsId: 'github-pat',
                                            usernameVariable: 'GIT_USER', passwordVariable: 'GIT_TOKEN')]) {
            sh '''
              git config user.email "jenkins@cdx.local"; git config user.name "Jenkins CDX"
              REMOTE="https://${GIT_USER}:${GIT_TOKEN}@$(git config --get remote.origin.url | sed 's#https://##')"
              git fetch --tags "$REMOTE" >/dev/null 2>&1 || true
              for c in charts/golden-paths/*/; do
                name=$(basename "$c"); version=$(helm show chart "$c" | sed -n 's/^version: //p')
                tag="${name}-v${version}"
                if git rev-parse "$tag" >/dev/null 2>&1; then
                  echo "= $tag ya existe"
                else
                  git tag -a "$tag" -m "Golden path ${name} ${version}" && git push "$REMOTE" "$tag"
                  echo "+ Publicado $tag"
                fi
              done
            '''
          }
        }
      }
    }
  }
}
