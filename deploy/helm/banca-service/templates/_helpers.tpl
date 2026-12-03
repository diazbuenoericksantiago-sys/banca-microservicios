{{- define "banca-service.name" -}}
{{- default .Chart.Name .Values.nameOverride | trunc 63 | trimSuffix "-" }}
{{- end }}

{{- define "banca-service.fullname" -}}
{{- if .Values.fullnameOverride }}
{{- .Values.fullnameOverride | trunc 63 | trimSuffix "-" }}
{{- else }}
{{- .Release.Name | trunc 63 | trimSuffix "-" }}
{{- end }}
{{- end }}

{{- define "banca-service.selectorLabels" -}}
app.kubernetes.io/name: {{ include "banca-service.fullname" . }}
app.kubernetes.io/instance: {{ .Release.Name }}
{{- end }}

{{- define "banca-service.labels" -}}
{{ include "banca-service.selectorLabels" . }}
app.kubernetes.io/version: {{ default .Chart.AppVersion .Values.image.tag | trunc 63 | quote }}
app.kubernetes.io/part-of: banca
app.kubernetes.io/managed-by: {{ .Release.Service }}
helm.sh/chart: {{ printf "%s-%s" .Chart.Name .Chart.Version }}
{{- end }}

{{- define "banca-service.serviceAccountName" -}}
{{- default (include "banca-service.fullname" .) .Values.serviceAccount.name }}
{{- end }}

{{- define "banca-service.secretName" -}}
{{- printf "%s-secrets" (include "banca-service.fullname" .) }}
{{- end }}

{{/* Clave del Secret derivada de la ruta del archivo (las claves no admiten "/") */}}
{{- define "banca-service.secretKey" -}}
{{- . | replace "/" "_" }}
{{- end }}
