# ADR-0005: Vault + External Secrets Operator para secretos

- **Estado:** Aceptada
- **Fecha:** 2026-12-09
- **Decisores:** equipo de plataforma

## Contexto

Los secretos no pueden estar en Git, pero GitOps quiere todo en Git. Necesitamos un almacén central, auditable, con rotación, y que funcione con cualquier aplicación sin cambios.

## Decisión

**HashiCorp Vault** (KV v2) como almacén y **External Secrets Operator** para crear Secrets de Kubernetes a partir de referencias declaradas en Git. ESO se autentica con auth/kubernetes (sin tokens estáticos). Convención de rutas `cdx/<entorno>/<servicio>/<nombre>`.

## Alternativas consideradas

- **Sealed Secrets / SOPS:** secretos cifrados en Git; simple, pero la rotación y la auditoría son peores y la clave de descifrado es un punto crítico.
- **Vault Agent Injector:** evita el Secret en etcd, pero exige sidecars y cambios en las apps.
- **Secret manager de la nube:** no aplica en on-premise; ESO permitiría cambiar de proveedor sin cambiar los ExternalSecrets.

## Consecuencias

- Ningún valor sensible en Git; auditoría de accesos en Vault.
- Vault es crítico: HA y auto-unseal en producción; en el laboratorio, init/unseal manual.
- Los Secrets existen en etcd: cifrado de etcd en reposo y RBAC estricto.
