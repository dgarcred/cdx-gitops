import com.cdx.pipeline.Defaults

/**
 * GOLDEN PATH DE CI · Microservicio Java (Maven + Spring Boot) con DevSecOps
 *
 * Qué hace según el disparador (trunk-based development):
 *
 *  PR / rama   → secretos · build+tests · Dockerfile · dependencias/IaC          (validar, no publica)
 *  main        → + imagen (2 etiquetas) · escaneo · SBOM · firma
 *                → commit en envs/dev (Argo CD despliega)
 *                → PR "promote/<app>-pre" (se crea o se actualiza)
 *  tag vX.Y.Z  → NO recompila: busca la imagen del commit (sha-xxxxxxx), le añade la
 *                etiqueta X.Y.Z, verifica su firma → PR "promote/<app>-pro"
 *
 * Uso: @Library('cdx-lib') _
 *      javaServicePipeline(appName: 'demo-app')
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
            env.IS_MAIN = (env.BRANCH_NAME == cfg.mainBranch) ? 'true' : 'false'
            env.IS_RELEASE = env.TAG_NAME ? 'true' : 'false'
            env.IMAGE_TAG = env.TAG_NAME ? env.TAG_NAME.replaceFirst(/^v/, '') : imageTag(cfg.baseVersion ?: '1.0')
            env.COMMIT_ALIAS = imageTag.commitAlias()
            env.IMAGE_REPO = "${cfg.registryPull}/${cfg.appName}"
            currentBuild.displayName = "#${env.BUILD_NUMBER} · ${env.IMAGE_TAG}"
            echo "App: ${cfg.appName} · Rama: ${env.BRANCH_NAME} · PR: ${env.CHANGE_ID ?: '-'} · Tag: ${env.TAG_NAME ?: '-'}"
          }
        }
      }

      // ───────────── 1. Validación (siempre, salvo en releases) ─────────────
      stage('Secrets scan') {
        when { expression { cfg.secretScan && env.IS_RELEASE == 'false' } }
        steps { secretScan() }
      }

      stage('Build & unit tests') {
        when { expression { env.IS_RELEASE == 'false' } }
        steps { sh 'mvn -B -ntp verify' }
        post {
          always { junit testResults: 'target/surefire-reports/*.xml', allowEmptyResults: true }
        }
      }

      stage('Security checks') {
        when { expression { env.IS_RELEASE == 'false' } }
        failFast true
        parallel {
          stage('Dockerfile lint') {
            when { expression { cfg.dockerfileLint } }
            steps { lintDockerfile() }
          }
          stage('Dependencies & IaC') {
            when { expression { cfg.dependencyScan } }
            steps { dependencyScan(cfg.scanSeverity) }
          }
          stage('SAST (Sonar)') {
            when { expression { cfg.sonar == true } }
            steps {
              withCredentials([string(credentialsId: 'sonar-token', variable: 'SONAR_TOKEN')]) {
                sh 'mvn -B -ntp sonar:sonar -Dsonar.token=$SONAR_TOKEN'
              }
            }
          }
        }
      }

      // ───────────── 2. Supply chain (solo main) ─────────────
      stage('Supply chain') {
        when { expression { env.IS_MAIN == 'true' } }
        stages {
          stage('Build & push image') {
            steps {
              script {
                Map img = buildImage(registry: cfg.registryPush, name: cfg.appName,
                                     tag: env.IMAGE_TAG, extraTags: [env.COMMIT_ALIAS])
                env.IMAGE_DIGEST = img.digest
                env.IMAGE_REF = img.ref
              }
            }
          }
          stage('Image scan') {
            steps { scanImage(ref: env.IMAGE_REF, severity: cfg.scanSeverity) }
          }
          stage('SBOM') {
            when { expression { cfg.sbom } }
            steps { sbom(ref: env.IMAGE_REF) }
          }
          stage('Sign & attest') {
            when { expression { cfg.sign } }
            steps { script { cosign.signAndAttest(cfg, env.IMAGE_REF) } }
          }
        }
      }

      // ───────────── 3. Entrega continua a dev + candidata a pre (solo main) ─────────────
      stage('Deploy dev (GitOps)') {
        when { expression { env.IS_MAIN == 'true' } }
        steps {
          gitopsUpdate(appName: cfg.appName, environment: cfg.deployEnv, mode: 'commit',
                       repository: env.IMAGE_REPO, tag: env.IMAGE_TAG, digest: env.IMAGE_DIGEST,
                       configRepo: cfg.configRepo, credentials: cfg.gitCredentials)
        }
      }
      stage('Promotion PR → pre') {
        when { expression { env.IS_MAIN == 'true' && cfg.autoPromoteToPre } }
        steps {
          gitopsUpdate(appName: cfg.appName, environment: 'pre', mode: 'pr',
                       repository: env.IMAGE_REPO, tag: env.IMAGE_TAG, digest: env.IMAGE_DIGEST,
                       configRepo: cfg.configRepo, credentials: cfg.gitCredentials)
        }
      }

      // ───────────── 4. Release (tag vX.Y.Z): misma imagen, nueva etiqueta ─────────────
      stage('Release') {
        when { expression { env.IS_RELEASE == 'true' } }
        stages {
          stage('Retag (sin recompilar)') {
            steps {
              script {
                env.IMAGE_DIGEST = retagImage(registry: cfg.registryPush, name: cfg.appName,
                                              from: env.COMMIT_ALIAS, to: env.IMAGE_TAG)
                env.IMAGE_REF = "${cfg.registryPush}/${cfg.appName}@${env.IMAGE_DIGEST}"
              }
            }
          }
          stage('Verify signature') {
            when { expression { cfg.sign } }
            steps { script { cosign.verify(cfg, env.IMAGE_REF) } }
          }
          stage('Promotion PR → pro') {
            steps {
              gitopsUpdate(appName: cfg.appName, environment: cfg.releaseEnv, mode: 'pr',
                           repository: env.IMAGE_REPO, tag: env.IMAGE_TAG, digest: env.IMAGE_DIGEST,
                           configRepo: cfg.configRepo, credentials: cfg.gitCredentials)
            }
          }
        }
      }
    }

    post {
      success { echo "✔ ${cfg.appName} ${env.IMAGE_TAG}: OK" }
      failure { echo "✘ ${cfg.appName}: fallo en ${env.BUILD_URL}" }
      // Aquí iría la notificación (Slack/Teams/correo) del estándar
    }
  }
}
