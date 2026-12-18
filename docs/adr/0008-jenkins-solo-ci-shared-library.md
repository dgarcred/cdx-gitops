# ADR-0008: Jenkins solo para CI, con shared library; Argo CD para CD

- **Estado:** Aceptada
- **Fecha:** 2026-12-09
- **Decisores:** equipo de plataforma

## Contexto

La organización usa Jenkins. Cada equipo escribía pipelines distintos y algunos desplegaban con credenciales de clúster desde el CI.

## Decisión

Jenkins hace **solo CI** y termina actualizando Git. La lógica vive en una **shared library** versionada (`cdx-lib`) con plantillas por tipo de software y pasos reutilizables; los Jenkinsfile son de pocas líneas. Jenkins se gestiona como código (Helm + Argo CD, JCasC, Job DSL, credenciales desde Vault) y usa agentes efímeros en Kubernetes con el controlador sin ejecutores.

## Alternativas consideradas

- **Tekton:** nativo de Kubernetes y encaja en OpenShift; implicaría migrar todo el conocimiento y los pipelines existentes.
- **GitHub Actions / GitLab CI:** menos operación, pero depende de dónde viva el código y de las restricciones de la organización.
- **Jenkins desplegando directamente:** menos piezas, pero rompe GitOps y amplía la superficie de ataque.

## Consecuencias

- Pipelines homogéneos y mejoras centralizadas (un cambio en la librería llega a todos).
- La librería es código crítico: tests, versionado y revisión.
- Jenkins sigue requiriendo mantenimiento (plugins): versiones fijadas y actualización periódica.
