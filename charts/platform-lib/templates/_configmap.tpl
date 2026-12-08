{{- define "platform-lib.configmap" -}}
{{ $configMap := .Values.configMap | default dict }}
{{- if $configMap.enabled }}
apiVersion: v1
kind: ConfigMap
metadata:
  name: {{ $configMap.name | default .Release.Name }}
  labels:
    {{- include "platform-lib.labels" . | nindent 4 }}
  annotations:
    argocd.argoproj.io/sync-wave: "-1"
data:
  {{- range $key, $value := $configMap.values }}
    {{ $key }}: {{ $value | quote }}
  {{- end }}
  {{- range $key, $value := $configMap.files }}
    {{ $key }}: |
  {{ $value | indent 4 }}
  {{- end }}
{{- end }}
{{- end }}
