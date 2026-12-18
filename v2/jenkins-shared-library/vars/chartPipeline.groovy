/**
 * CI del repositorio GitOps (cdx-gitops). "Shift left": cualquier error de un chart,
 * de unos values o de una política se detecta en la PR, no en el clúster.
 *
 *   1. YAML lint                 → sintaxis y estilo
 *   2. Dependencias de charts    → libs → golden paths
 *   3. helm lint (chart-testing) → cada chart con sus ci/*-values.yaml
 *   4. helm unittest             → contrato del golden path (tests en charts/*/tests)
 *   5. Render de TODOS los servicios de envs/ (como Argo CD)
 *   6. kubeconform               → validación contra los schemas de Kubernetes y CRDs
 *   7. Kyverno CLI               → los manifiestos cumplen las políticas del clúster
 *   8. Release de golden paths   → en main, etiqueta git <chart>-v<versión> si es nueva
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
    }
    stages {
      stage('YAML lint') {
        steps { sh 'yamllint -c .yamllint .' }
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
                  wget -qO- "https://github.com/kyverno/kyverno/releases/download/${KYVERNO_VERSION}/kyverno-cli_${KYVERNO_VERSION}_linux_x86_64.tar.gz" | tar -xz -C /tmp kyverno
                  /tmp/kyverno apply platform/manifests/kyverno-policies/ \
                    --resource rendered/ \
                    --values-file ci/kyverno-values.yaml \
                    --audit-warn
                '''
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
