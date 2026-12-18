{{/*
cdx.name: nombre de todos los objetos = nombre del release (= nombre del servicio).
*/}}
{{- define "cdx.name" -}}
{{- .Release.Name | trunc 63 | trimSuffix "-" -}}
{{- end -}}

{{/*
cdx.environment: entorno (dev|pre|pro). Lo inyecta el ApplicationSet como parámetro.
*/}}
{{- define "cdx.environment" -}}
{{- $env := .Values.environment | default "" -}}
{{- if not (has $env (list "dev" "pre" "pro")) -}}
{{- fail (printf "cdx: 'environment' debe ser dev, pre o pro (recibido: '%s')" $env) -}}
{{- end -}}
{{- $env -}}
{{- end -}}
