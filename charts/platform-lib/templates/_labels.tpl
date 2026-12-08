{{- define "platform-lib.labels" -}}
app.kubernetes.io/name: {{ .Release.Name }}
app.kubernetes.io/version: {{ .Values.image.tag | quote }}
app.kubernetes.io/managed-by: {{ .Release.Service }}
team: {{ required "El valor 'team' es obligatorio" .Values.team }}
{{- end -}}
