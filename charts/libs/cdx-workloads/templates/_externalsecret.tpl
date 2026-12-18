{{/*
Un ExternalSecret por cada entrada de .Values.secrets.
Convención de rutas en Vault (si no se indica vaultPath):
    cdx/<entorno>/<servicio>/<name>
El Secret resultante se llama <servicio>-<name> y se inyecta con envFrom.
*/}}
{{- define "cdx.externalSecrets" -}}
{{- $root := . -}}
{{- range .Values.secrets }}
---
apiVersion: external-secrets.io/v1
kind: ExternalSecret
metadata:
  name: {{ include "cdx.name" $root }}-{{ required "cdx: cada secreto necesita 'name'" .name }}
  labels:
    {{- include "cdx.labels" $root | nindent 4 }}
spec:
  refreshInterval: {{ .refreshInterval | default "1h" }}
  secretStoreRef:
    kind: ClusterSecretStore
    name: {{ $root.Values.secretStore | default "vault" }}
  target:
    name: {{ include "cdx.name" $root }}-{{ .name }}
    creationPolicy: Owner
  dataFrom:
    - extract:
        key: {{ .vaultPath | default (printf "cdx/%s/%s/%s" (include "cdx.environment" $root) (include "cdx.name" $root) .name) }}
{{- end }}
{{- end -}}
