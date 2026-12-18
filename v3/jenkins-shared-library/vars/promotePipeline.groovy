/**
 * PROMOCIÓN MANUAL entre entornos (dev → pre → pro).
 * El camino normal es automático (main → PR a pre; tag vX.Y.Z → PR a pro, ver
 * javaServicePipeline). Este job es para los casos excepcionales: repetir una
 * promoción, promocionar a pro sin etiqueta (hotfix) o volver a una versión anterior.
 *
 * No recompila nada: promociona EXACTAMENTE la imagen validada en el entorno
 * anterior ("build once, deploy many"). Crea una Pull Request en cdx-gitops:
 * la aprobación de la PR es la aprobación del cambio, y queda auditada en Git.
 */
def call(Map cfg = [:]) {
  String configRepo = cfg.configRepo
  pipeline {
    agent {
      kubernetes {
        yaml libraryResource('podTemplates/gitops.yaml')
      }
    }
    parameters {
      string(name: 'APP', defaultValue: 'demo-app', description: 'Servicio a promocionar')
      choice(name: 'FROM', choices: ['dev', 'pre'], description: 'Entorno origen')
      choice(name: 'TO', choices: ['pre', 'pro'], description: 'Entorno destino')
    }
    options {
      timeout(time: 15, unit: 'MINUTES')
      timestamps()
    }
    stages {
      stage('Validar') {
        steps {
          script {
            if (params.FROM == params.TO || (params.FROM == 'dev' && params.TO == 'pro')) {
              error("Promoción no permitida: ${params.FROM} → ${params.TO}. Orden obligatorio: dev → pre → pro")
            }
          }
        }
      }
      stage('Leer versión origen') {
        steps {
          withCredentials([usernamePassword(credentialsId: 'github-pat',
                                            usernameVariable: 'GIT_USER', passwordVariable: 'GIT_TOKEN')]) {
            container('git') {
              sh "rm -rf src && git clone --depth 1 https://\${GIT_USER}:\${GIT_TOKEN}@${configRepo} src"
            }
          }
          container('yq') {
            script {
              String f = "src/envs/${params.FROM}/${params.APP}/values.yaml"
              env.PROMO_REPO = sh(script: "yq '.image.repository' ${f}", returnStdout: true).trim()
              env.PROMO_TAG = sh(script: "yq '.image.tag' ${f}", returnStdout: true).trim()
              env.PROMO_DIGEST = sh(script: "yq '.image.digest // \"\"' ${f}", returnStdout: true).trim()
              echo "Se promocionará ${env.PROMO_REPO}:${env.PROMO_TAG} de ${params.FROM} a ${params.TO}"
            }
          }
        }
      }
      stage('Aprobación') {
        when { expression { params.TO == 'pro' } }
        steps {
          // Puerta manual adicional para producción
          input message: "¿Abrir PR para llevar ${params.APP}:${env.PROMO_TAG} a PRODUCCIÓN?", ok: 'Sí, abrir PR'
        }
      }
      stage('Abrir PR') {
        steps {
          gitopsUpdate(appName: params.APP, environment: params.TO, mode: 'pr',
                       repository: env.PROMO_REPO, tag: env.PROMO_TAG, digest: env.PROMO_DIGEST,
                       configRepo: configRepo, credentials: 'github-pat')
        }
      }
    }
  }
}
