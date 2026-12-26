{{/*
cdx.podSpec: especificación de pod común a Deployment y CronJob.
Parámetros (dict): root (contexto), withPorts (bool), withProbes (bool)
*/}}
{{- define "cdx.podSpec" -}}
{{- $root := .root -}}
{{- $v := $root.Values -}}
serviceAccountName: {{ include "cdx.name" $root }}
securityContext:
  {{- include "cdx.podSecurityContext" $root | nindent 2 }}
{{- with $v.topologySpread }}
{{- if . }}
topologySpreadConstraints:
  - maxSkew: 1
    topologyKey: kubernetes.io/hostname
    whenUnsatisfiable: ScheduleAnyway
    labelSelector:
      matchLabels:
        {{- include "cdx.selectorLabels" $root | nindent 8 }}
{{- end }}
{{- end }}
{{- if $v.readOnlyRootFilesystem }}
# Raíz de solo lectura: /tmp es el único directorio escribible
volumes:
  - name: tmp
    emptyDir: {}
{{- end }}
containers:
  - name: {{ include "cdx.name" $root }}
    image: {{ include "cdx.image" $root }}
    imagePullPolicy: {{ $v.image.pullPolicy | default "IfNotPresent" }}
    {{- with $v.args }}
    args:
      {{- toYaml . | nindent 6 }}
    {{- end }}
    {{- if and .withPorts $v.port }}
    ports:
      - name: http
        containerPort: {{ $v.port }}
        protocol: TCP
    {{- end }}
    env:
      - name: CDX_ENVIRONMENT
        value: {{ include "cdx.environment" $root | quote }}
      {{- range $key, $value := $v.env }}
      - name: {{ $key }}
        value: {{ $value | quote }}
      {{- end }}
    {{- if $v.secrets }}
    envFrom:
      {{- range $v.secrets }}
      - secretRef:
          name: {{ include "cdx.name" $root }}-{{ .name }}
      {{- end }}
    {{- end }}
    securityContext:
      {{- include "cdx.containerSecurityContext" $root | nindent 6 }}
    {{- if $v.readOnlyRootFilesystem }}
    volumeMounts:
      - name: tmp
        mountPath: /tmp
    {{- end }}
    resources:
      {{- include "cdx.resources" $root | nindent 6 }}
    {{- if and .withProbes $v.port $v.probes }}
    readinessProbe:
      httpGet:
        path: {{ $v.probes.readinessPath | default "/" }}
        port: http
      periodSeconds: 10
      failureThreshold: 3
    livenessProbe:
      httpGet:
        path: {{ $v.probes.livenessPath | default "/" }}
        port: http
      periodSeconds: 20
      failureThreshold: 3
    {{- if $v.probes.startup }}
    # Aplicaciones de arranque lento (p. ej. Java): la liveness no empieza
    # hasta que la startupProbe pasa (hasta 150 s aquí).
    startupProbe:
      httpGet:
        path: {{ $v.probes.livenessPath | default "/" }}
        port: http
      periodSeconds: 5
      failureThreshold: 30
    {{- end }}
    {{- end }}
{{- end -}}
