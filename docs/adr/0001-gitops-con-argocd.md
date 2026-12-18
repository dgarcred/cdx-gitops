# ADR-0001: GitOps con Argo CD como único mecanismo de despliegue

- **Estado:** Aceptada
- **Fecha:** 2026-12-09
- **Decisores:** equipo de plataforma

## Contexto

Necesitamos despliegues reproducibles, auditables y con rollback sencillo en varios entornos, y evitar que el estado de los clústeres se desvíe de lo documentado. Hoy (en muchos equipos) se despliega desde los pipelines con `kubectl`/`helm` y credenciales de clúster en el CI.

## Decisión

Todo lo que corre en los clústeres se declara en Git y lo aplica **Argo CD**. Los pipelines no despliegan: actualizan versiones en el repositorio de configuración.

## Alternativas consideradas

- **Despliegue desde el CI (helm upgrade):** simple, pero el CI necesita credenciales de clúster, no hay detección de drift y el estado real no está en un único sitio.
- **Flux:** GitOps igual de válido y más ligero; Argo CD aporta interfaz web, RBAC por proyecto y ApplicationSets, útiles para equipos de producto y para un Centro de Excelencia.

## Consecuencias

- Rollback = `git revert`; auditoría = historial de Git.
- Argo CD se convierte en pieza crítica: se gestiona a sí mismo, con versión fijada y backups de su configuración (que ya está en Git).
- Hay que resolver los secretos fuera de Git (ADR-0005).
