{{- define "platform-lib.deployment" -}}
{{- $sizes := dict
      "small"  (dict "requests" (dict "cpu" "50m"  "memory" "128Mi") "limits" (dict "memory" "256Mi"))
      "medium" (dict "requests" (dict "cpu" "200m" "memory" "512Mi") "limits" (dict "memory" "1Gi"))
      "large"  (dict "requests" (dict "cpu" "500m" "memory" "1Gi")   "limits" (dict "memory" "2Gi")) }}
{{- $startupProbe := .Values.startupProbe | default dict }}
apiVersion: apps/v1
kind: Deployment
metadata:
  name: {{ .Release.Name }}
  labels:
    {{- include "platform-lib.labels" . | nindent 4 }}
  annotations:
    argocd.argoproj.io/sync-wave: "1"
spec:
  replicas: {{ .Values.replicaCount | default 1 }}
  selector:
    matchLabels:
      app.kubernetes.io/name: {{ .Release.Name }}
  template:
    metadata:
      labels:
        {{- include "platform-lib.labels" . | nindent 8 }}
    spec:
      securityContext:
        runAsNonRoot: true
      containers:
        - name: app
          image: "{{ required "image.repository es obligatorio" .Values.image.repository }}:{{ required "image.tag es obligatorio" .Values.image.tag }}"
          ports:
            - containerPort: {{ .Values.port | default 8080 }}
          resources:
            {{- toYaml (get $sizes (.Values.size | default "small")) | nindent 12 }}
          {{- if ($startupProbe.enabled | default true) }}
          startupProbe:
            httpGet:
              path: {{ .Values.probePath | default "/" }}
              port: {{ .Values.port | default 8080 }}
            periodSeconds: 10
            timeoutSeconds: 5
            failureThreshold: 30
          {{- end }}
          readinessProbe:
            httpGet:
              path: {{ .Values.probePath | default "/" }}
              port: {{ .Values.port | default 8080 }}
            periodSeconds: 10
            timeoutSeconds: 3
            failureThreshold: 3
          livenessProbe:
            httpGet:
              path: {{ .Values.probePath | default "/" }}
              port: {{ .Values.port | default 8080 }}
            periodSeconds: 20
            timeoutSeconds: 3
            failureThreshold: 3
{{- end -}}
