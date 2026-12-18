{{/*
cdx.image: "<repository>:<tag>" con validaciones del estándar:
  - repository y tag obligatorios
  - 'latest' prohibido (trazabilidad y rollback)
*/}}
{{- define "cdx.image" -}}
{{- $repo := required "cdx: 'image.repository' es obligatorio" .Values.image.repository -}}
{{- $tag := required "cdx: 'image.tag' es obligatorio" .Values.image.tag | toString -}}
{{- if eq $tag "latest" -}}
{{- fail "cdx: la etiqueta 'latest' no está permitida; usa una versión inmutable" -}}
{{- end -}}
{{- printf "%s:%s" $repo $tag -}}
{{- end -}}
