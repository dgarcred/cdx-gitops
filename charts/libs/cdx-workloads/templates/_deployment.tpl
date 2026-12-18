{{- define "cdx.deployment" -}}
apiVersion: apps/v1
kind: Deployment
metadata:
  name: {{ include "cdx.name" . }}
  labels:
    {{- include "cdx.labels" . | nindent 4 }}
spec:
  {{- if not .Values.autoscaling.enabled }}
  replicas: {{ .Values.replicaCount | default 1 }}
  {{- end }}
  revisionHistoryLimit: 3
  selector:
    matchLabels:
      {{- include "cdx.selectorLabels" . | nindent 6 }}
  strategy:
    type: RollingUpdate
    rollingUpdate:
      maxSurge: 25%
      maxUnavailable: 0
  template:
    metadata:
      labels:
        {{- include "cdx.labels" . | nindent 8 }}
    spec:
      {{- include "cdx.podSpec" (dict "root" . "withPorts" .Values.service.enabled "withProbes" true) | nindent 6 }}
{{- end -}}
