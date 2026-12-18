{{/*
Contextos de seguridad del estándar (compatibles con OpenShift restricted-v2 y
con Pod Security "restricted"): sin root, sin escalada, sin capabilities, seccomp.
*/}}
{{- define "cdx.podSecurityContext" -}}
runAsNonRoot: true
seccompProfile:
  type: RuntimeDefault
{{- end -}}

{{- define "cdx.containerSecurityContext" -}}
allowPrivilegeEscalation: false
readOnlyRootFilesystem: {{ .Values.readOnlyRootFilesystem | default false }}
capabilities:
  drop: ["ALL"]
{{- end -}}
