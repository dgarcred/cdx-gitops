/**
 * GOLDEN PATH DE CI · Librería Java compartida (no se despliega: se publica)
 *   rama/PR → verify
 *   main    → publica SNAPSHOT en Nexus
 *   tag     → publica la versión de release (inmutable) en Nexus
 *
 * Requiere: credencial 'nexus' (usuario/contraseña) y distributionManagement en el pom.
 * (En el laboratorio no hay Nexus: este pipeline es de referencia.)
 */
def call(Map cfg = [:]) {
  pipeline {
    agent {
      kubernetes {
        yaml libraryResource('podTemplates/java.yaml')
        defaultContainer 'maven'
      }
    }
    options {
      timeout(time: 20, unit: 'MINUTES')
      timestamps()
    }
    stages {
      stage('Verify') {
        steps { sh 'mvn -B -ntp verify' }
        post { always { junit testResults: '**/surefire-reports/*.xml', allowEmptyResults: true } }
      }
      stage('Set release version') {
        when { buildingTag() }
        steps {
          sh "mvn -B -ntp versions:set -DnewVersion=${env.TAG_NAME.replaceFirst(/^v/, '')} -DgenerateBackupPoms=false"
        }
      }
      stage('Publish') {
        when { anyOf { branch 'main'; buildingTag() } }
        steps {
          withCredentials([usernamePassword(credentialsId: cfg.nexusCredentials ?: 'nexus',
                                            usernameVariable: 'NEXUS_USER', passwordVariable: 'NEXUS_PASS')]) {
            // settings.xml del estándar en resources/ de la librería (ejercicio)
            sh 'mvn -B -ntp deploy -DskipTests -s ci-settings.xml'
          }
        }
      }
    }
  }
}
