{{/*
cdx.image: referencia de imagen con las reglas del estándar:
  - repository y tag obligatorios
  - 'latest' prohibido (trazabilidad y rollback)
  - si hay digest: "<repository>:<tag>@<digest>" → la referencia es INMUTABLE
    (aunque alguien sobrescriba la etiqueta en el registro, se ejecuta exactamente
     la imagen que se escaneó y firmó). El pipeline escribe el digest en los values.
*/}}
{{- define "cdx.image" -}}
{{- $repo := required "cdx: 'image.repository' es obligatorio" .Values.image.repository -}}
{{- $tag := required "cdx: 'image.tag' es obligatorio" .Values.image.tag | toString -}}
{{- if eq $tag "latest" -}}
{{- fail "cdx: la etiqueta 'latest' no está permitida; usa una versión inmutable" -}}
{{- end -}}
{{- $digest := .Values.image.digest | default "" | toString -}}
{{- if $digest -}}
{{- if not (regexMatch "^sha256:[a-f0-9]{64}$" $digest) -}}
{{- fail (printf "cdx: 'image.digest' no es un digest sha256 válido: %s" $digest) -}}
{{- end -}}
{{- printf "%s:%s@%s" $repo $tag $digest -}}
{{- else -}}
{{- printf "%s:%s" $repo $tag -}}
{{- end -}}
{{- end -}}
