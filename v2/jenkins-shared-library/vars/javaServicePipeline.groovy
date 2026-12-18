import com.cdx.pipeline.Defaults

/**
 * GOLDEN PATH DE CI · Microservicio Java (Maven + Spring Boot)
 *
 * Flujo según el tipo de build (trunk-based development):
 *   rama/PR  → build + tests                    (feedback rápido, no publica nada)
 *   main     → + imagen + escaneo + deploy dev   (despliegue continuo a dev vía GitOps)
 *   tag vX.Y.Z → + imagen de release + PR a pre (la promoción la aprueba un humano en la PR)
 *
 * Uso mínimo en el Jenkinsfile del servicio:
 *   @Library('cdx-lib') _
 *   javaServicePipeline(appName: 'demo-app')
 *
 * Opciones: baseVersion, sonar (bool), scanSeverity, deployEnv, timeoutMinutes...
 */
def call(Map userCfg = [:]) {
  Map cfg = Defaults.merge(userCfg)

  pipeline {
    agent {
      kubernetes {
        yaml libraryResource('podTemplates/java.yaml')
        defaultContainer 'maven'
      }
    }

    options {
      timeout(time: cfg.timeoutMinutes, unit: 'MINUTES')
      buildDiscarder(logRotator(numToKeepStr: '20'))
      disableConcurrentBuilds(abortPrevious: true)
      timestamps()
    }

    stages {
      stage('Init') {
        steps {
          script {
            env.IMAGE_TAG = imageTag(cfg.baseVersion ?: '1.0')
            env.IMAGE_REPO = "${cfg.registryPull}/${cfg.appName}"
            currentBuild.displayName = "#${env.BUILD_NUMBER} · ${env.IMAGE_TAG}"
            echo "App: ${cfg.appName} · Rama: ${env.BRANCH_NAME} · Tag: ${env.TAG_NAME ?: '-'}"
          }
        }
      }

      stage('Build & unit tests') {
        steps {
          sh 'mvn -B -ntp verify'
        }
        post {
          always {
            junit testResults: 'target/surefire-reports/*.xml', allowEmptyResults: true
          }
        }
      }

      stage('Static analysis') {
        when { expression { cfg.sonar == true } }
        steps {
          withCredentials([string(credentialsId: 'sonar-token', variable: 'SONAR_TOKEN')]) {
            sh 'mvn -B -ntp sonar:sonar -Dsonar.token=$SONAR_TOKEN'
          }
        }
      }

      stage('Container image') {
        when {
          anyOf {
            expression { env.BRANCH_NAME == cfg.mainBranch }
            buildingTag()
          }
        }
        stages {
          stage('Build & push') {
            steps {
              script {
                env.IMAGE = buildImage(registry: cfg.registryPush, name: cfg.appName, tag: env.IMAGE_TAG)
              }
            }
          }
          stage('Security scan') {
            steps {
              scanImage(image: env.IMAGE, severity: cfg.scanSeverity)
            }
          }
        }
      }

      stage('Deploy dev (GitOps)') {
        when { expression { env.BRANCH_NAME == cfg.mainBranch } }
        steps {
          gitopsUpdate(appName: cfg.appName, environment: cfg.deployEnv, mode: 'commit',
                       repository: env.IMAGE_REPO, tag: env.IMAGE_TAG,
                       configRepo: cfg.configRepo, credentials: cfg.gitCredentials)
        }
      }

      stage('Release → PR a pre') {
        when { buildingTag() }
        steps {
          gitopsUpdate(appName: cfg.appName, environment: 'pre', mode: 'pr',
                       repository: env.IMAGE_REPO, tag: env.IMAGE_TAG,
                       configRepo: cfg.configRepo, credentials: cfg.gitCredentials)
        }
      }
    }

    post {
      success { echo "✔ ${cfg.appName} ${env.IMAGE_TAG}: OK" }
      failure { echo "✘ ${cfg.appName}: fallo en el build ${env.BUILD_URL}" }
      // Aquí iría la notificación (Slack/Teams/correo) del estándar
    }
  }
}
