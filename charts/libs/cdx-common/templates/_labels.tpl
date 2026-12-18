{{/*
Etiquetas de selección: ESTABLES. Nunca incluyas aquí la versión: el selector de un
Deployment es inmutable y cambiarlo obliga a recrearlo.
*/}}
{{- define "cdx.selectorLabels" -}}
app.kubernetes.io/name: {{ include "cdx.name" . }}
app.kubernetes.io/instance: {{ .Release.Name }}
{{- end -}}

{{/*
Etiquetas estándar de todos los objetos (convención app.kubernetes.io + propiedad).
*/}}
{{- define "cdx.labels" -}}
{{ include "cdx.selectorLabels" . }}
app.kubernetes.io/version: {{ .Values.image.tag | default "na" | toString | quote }}
app.kubernetes.io/part-of: cdx
app.kubernetes.io/managed-by: {{ .Release.Service }}
helm.sh/chart: {{ printf "%s-%s" .Chart.Name .Chart.Version | replace "+" "_" }}
team: {{ required "cdx: 'team' es obligatorio" .Values.team | quote }}
cdx.io/environment: {{ include "cdx.environment" . }}
{{- end -}}
