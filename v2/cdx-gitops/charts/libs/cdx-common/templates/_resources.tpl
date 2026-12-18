{{/*
cdx.resources: perfiles de tamaño (t-shirt sizing).
Por qué: un chart compartido con requests fijos para todos lleva a desperdicio
(lección aprendida en un análisis de rightsizing real). Los perfiles dan valores
razonables por defecto y "custom" permite ajustar con datos (KRR, Prometheus).
Sin límite de CPU a propósito (evita throttling); siempre con límite de memoria.
*/}}
{{- define "cdx.resources" -}}
{{- $sizes := dict
      "small"  (dict "requests" (dict "cpu" "50m"  "memory" "128Mi") "limits" (dict "memory" "256Mi"))
      "medium" (dict "requests" (dict "cpu" "200m" "memory" "512Mi") "limits" (dict "memory" "1Gi"))
      "large"  (dict "requests" (dict "cpu" "500m" "memory" "1Gi")   "limits" (dict "memory" "2Gi")) -}}
{{- $size := .Values.size | default "small" -}}
{{- if eq $size "custom" -}}
{{- if empty .Values.resources -}}
{{- fail "cdx: con size=custom hay que definir 'resources'" -}}
{{- end -}}
{{- toYaml .Values.resources -}}
{{- else if hasKey $sizes $size -}}
{{- toYaml (get $sizes $size) -}}
{{- else -}}
{{- fail (printf "cdx: size '%s' no válido (small|medium|large|custom)" $size) -}}
{{- end -}}
{{- end -}}
