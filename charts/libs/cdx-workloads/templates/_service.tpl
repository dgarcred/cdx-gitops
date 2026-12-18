{{- define "cdx.service" -}}
{{- if .Values.service.enabled }}
apiVersion: v1
kind: Service
metadata:
  name: {{ include "cdx.name" . }}
  labels:
    {{- include "cdx.labels" . | nindent 4 }}
spec:
  type: ClusterIP
  selector:
    {{- include "cdx.selectorLabels" . | nindent 4 }}
  ports:
    - name: http
      port: 80
      targetPort: http
      protocol: TCP
{{- end }}
{{- end -}}
