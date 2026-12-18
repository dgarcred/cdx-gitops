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
      stage('Secrets scan') {
        when { expression { cfg.secretScan } }
        steps { secretScan() }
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
      stage('Image, scan, SBOM & sign') {
        when { expression { env.BRANCH_NAME == cfg.mainBranch } }
        steps {
          lintDockerfile()
          script {
            Map img = buildImage(registry: cfg.registryPush, name: cfg.appName,
                                 tag: env.IMAGE_TAG, extraTags: [imageTag.commitAlias()])
            env.IMAGE_DIGEST = img.digest
            env.IMAGE_REF = img.ref
          }
          scanImage(ref: env.IMAGE_REF, severity: cfg.scanSeverity)
          sbom(ref: env.IMAGE_REF)
          script { if (cfg.sign) { cosign.signAndAttest(cfg, env.IMAGE_REF) } }
        }
      }
      stage('Deploy dev (GitOps)') {
        when { expression { env.BRANCH_NAME == cfg.mainBranch } }
        steps {
          gitopsUpdate(appName: cfg.appName, environment: cfg.deployEnv, mode: 'commit',
                       repository: env.IMAGE_REPO, tag: env.IMAGE_TAG, digest: env.IMAGE_DIGEST,
                       configRepo: cfg.configRepo, credentials: cfg.gitCredentials)
        }
      }
    }
  }
}
