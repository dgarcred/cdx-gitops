{{/*
Exposición HTTP con Gateway API. Los servicios NO crean Gateways: se cuelgan
del Gateway compartido de la plataforma (separación de responsabilidades).
*/}}
{{- define "cdx.httpRoute" -}}
{{- if .Values.route.enabled }}
apiVersion: gateway.networking.k8s.io/v1
kind: HTTPRoute
metadata:
  name: {{ include "cdx.name" . }}
  labels:
    {{- include "cdx.labels" . | nindent 4 }}
spec:
  parentRefs:
    - name: {{ .Values.route.gateway.name | default "cdx-gateway" }}
      namespace: {{ .Values.route.gateway.namespace | default "istio-ingress" }}
      sectionName: {{ .Values.route.gateway.sectionName | default "http" }}
  hostnames:
    - {{ required "cdx: 'route.hostname' es obligatorio si route.enabled=true" .Values.route.hostname | quote }}
  rules:
    - matches:
        - path:
            type: PathPrefix
            value: {{ .Values.route.path | default "/" }}
      {{- with .Values.route.timeout }}
      timeouts:
        request: {{ . }}
      {{- end }}
      backendRefs:
        - name: {{ include "cdx.name" . }}
          port: 80
{{- end }}
{{- end -}}
