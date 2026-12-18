{{/*
Una ServiceAccount por servicio: es su IDENTIDAD (Istio la usa como identidad
SPIFFE para mTLS y autorización; Vault podría usarla con auth/kubernetes).
*/}}
{{- define "cdx.serviceAccount" -}}
apiVersion: v1
kind: ServiceAccount
metadata:
  name: {{ include "cdx.name" . }}
  labels:
    {{- include "cdx.labels" . | nindent 4 }}
automountServiceAccountToken: {{ .Values.serviceAccount.automountToken | default false }}
{{- end -}}
