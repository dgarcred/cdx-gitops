import com.cdx.pipeline.Defaults

/**
 * GOLDEN PATH DE CI · Frontend (Angular/Node)
 *   npm ci → lint → tests → build → imagen nginx sin root → escaneo → GitOps dev
 *
 * El Dockerfile del frontend copia dist/ sobre nginxinc/nginx-unprivileged.
 */
def call(Map userCfg = [:]) {
  Map cfg = Defaults.merge([testCommand: 'npm run test:ci --if-present'] + userCfg)

  pipeline {
    agent {
      kubernetes {
        yaml libraryResource('podTemplates/node.yaml')
        defaultContainer 'node'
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
          }
        }
      }
      stage('Install') {
        steps { sh 'npm ci --no-audit --no-fund' }
      }
      stage('Quality') {
        // Lint y tests en paralelo: feedback más rápido
        parallel {
          stage('Lint') { steps { sh 'npm run lint --if-present' } }
          stage('Unit tests') { steps { sh cfg.testCommand } }
          stage('Dependency audit') { steps { sh 'npm audit --audit-level=critical --omit=dev' } }
        }
      }
      stage('Build') {
        steps { sh 'npm run build' }
      }
      stage('Image & scan') {
        when { expression { env.BRANCH_NAME == cfg.mainBranch } }
        steps {
          script {
            env.IMAGE = buildImage(registry: cfg.registryPush, name: cfg.appName, tag: env.IMAGE_TAG)
          }
          scanImage(image: env.IMAGE, severity: cfg.scanSeverity)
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
    }
  }
}
