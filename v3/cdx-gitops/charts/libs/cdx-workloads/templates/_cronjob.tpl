{{- define "cdx.cronJob" -}}
apiVersion: batch/v1
kind: CronJob
metadata:
  name: {{ include "cdx.name" . }}
  labels:
    {{- include "cdx.labels" . | nindent 4 }}
spec:
  schedule: {{ required "cdx: 'schedule' es obligatorio en un cronjob" .Values.schedule | quote }}
  timeZone: {{ .Values.timeZone | default "Europe/Madrid" | quote }}
  concurrencyPolicy: {{ .Values.concurrencyPolicy | default "Forbid" }}
  successfulJobsHistoryLimit: 3
  failedJobsHistoryLimit: 3
  jobTemplate:
    spec:
      backoffLimit: {{ .Values.backoffLimit | default 2 }}
      activeDeadlineSeconds: {{ .Values.activeDeadlineSeconds | default 3600 }}
      template:
        metadata:
          labels:
            {{- include "cdx.labels" . | nindent 12 }}
        spec:
          restartPolicy: Never
          {{- include "cdx.podSpec" (dict "root" . "withPorts" false "withProbes" false) | nindent 10 }}
{{- end -}}
