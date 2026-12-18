# 03 · App of Apps: cómo se despliega todo

## El patrón

Una **Application** de Argo CD puede desplegar… otras Applications. Así, una sola raíz
(`bootstrap/root.yaml`) genera un árbol completo:

```text
root  (bootstrap/roots)
├── platform   ola -10  → platform/apps/*.yaml      (una Application por herramienta)
│   ├── argocd               -30  Argo CD se gestiona a sí mismo
│   ├── gateway-api-crds     -30  CRDs de Gateway API
│   ├── istio-base           -20  CRDs de Istio
│   ├── kyverno              -20
│   ├── external-secrets     -20
│   ├── istiod / istio-cni / ztunnel   -15  Istio ambient
│   ├── vault                -10
│   ├── kyverno-policies     -10  platform/manifests/kyverno-policies
│   ├── secret-stores         -5  ClusterSecretStore → Vault
│   ├── gateway               -5  Gateway compartido
│   ├── jenkins-secrets       -3  ExternalSecrets de Jenkins
│   ├── jenkins                0  Jenkins (JCasC + Job DSL)
│   └── platform-routes        5  HTTPRoutes de Argo CD, Jenkins y Vault
└── workloads  ola 0    → workloads/ (recursivo)
    ├── projects/payments.yaml    AppProject por equipo
    └── appsets/services.yaml     ApplicationSet → una Application por servicio y entorno
```

## Por qué dos árboles

| | Plataforma | Negocio |
|---|---|---|
| Quién lo cambia | Equipo de plataforma | Equipos de producto (con revisión) |
| AppProject | `platform` (puede crear CRDs, webhooks, recursos de clúster) | uno por equipo (solo sus namespaces) |
| Ritmo de cambio | Bajo, cambios delicados | Alto, muchos despliegues al día |
| Fallo típico | Afecta a todos | Afecta a un servicio |

Separarlos permite **permisos distintos**, **ritmos distintos** y que un error en un
servicio nunca bloquee la sincronización de la plataforma (ni al revés).

## Olas (sync waves) y por qué necesitan una configuración especial

La anotación `argocd.argoproj.io/sync-wave` ordena la sincronización: Argo CD aplica una
ola, **espera a que esté sana** y pasa a la siguiente.

⚠️ Desde Argo CD 1.8, Argo CD **no evalúa la salud de los recursos `Application`**: sin
más, la ola de "Vault" se daría por buena al instante aunque Vault no estuviera listo.
Por eso `platform/values/argocd.yaml` añade un *health check* en Lua para
`argoproj.io/Application`. Sin él, el App of Apps con olas no funciona como se espera.

## Herramientas desde charts públicos: multi-source

Cada herramienta usa **dos fuentes**:

```yaml
sources:
  - repoURL: https://charts.jenkins.io     # 1. el chart oficial, versión FIJADA
    chart: jenkins
    targetRevision: 5.x.y
    helm:
      valueFiles:
        - $values/platform/values/jenkins.yaml
  - repoURL: https://github.com/<user>/cdx-gitops.git
    targetRevision: main
    ref: values                             # 2. nuestros values, versionados aquí
```

Así no hay que copiar el chart oficial ni mezclar nuestros values con él.

## Versiones fijadas

Todas las versiones de charts están fijadas en Git (`scripts/pin-chart-versions.sh`).
Nunca `latest` ni rangos en producción: el mismo commit debe producir siempre el mismo
clúster. Para actualizar: rama → ejecutar el script → revisar el diff y las *release
notes* → PR. En un equipo real esto lo automatiza **Renovate** (soporta Argo CD).

## Argo CD gestionándose a sí mismo

`bootstrap/01-argocd.sh` instala Argo CD con **la misma versión y los mismos values** que
`platform/apps/10-argocd.yaml`. Cuando la plataforma se sincroniza, Argo CD *adopta* su
propia instalación y a partir de ahí se actualiza por Git como cualquier otra
herramienta. Esa Application no tiene finalizer ni prune: borrarla no debe desinstalar
Argo CD.

## Cómo añadir una herramienta nueva

1. `platform/values/<herramienta>.yaml` con sus values (comentados).
2. `platform/apps/<NN>-<herramienta>.yaml` (copia una existente) con la ola adecuada.
3. Añade su repositorio de charts a `sourceRepos` del AppProject `platform`.
4. `./scripts/pin-chart-versions.sh`, commit y PR.
5. Si es un cambio de arquitectura, un ADR.

## Opciones de sincronización usadas

| Opción | Para qué |
|---|---|
| `automated.prune` | Borra del clúster lo que se borra de Git |
| `automated.selfHeal` | Revierte cambios manuales (drift) |
| `CreateNamespace=true` + `managedNamespaceMetadata` | Crea el namespace con sus etiquetas (ambient, gateway, equipo) |
| `ServerSideApply=true` | CRDs grandes (Kyverno, ESO, Gateway API) que superan el límite de la anotación de `kubectl apply` |
| `ignoreDifferences` | Campos que modifica otro controlador (p. ej. webhook de Istio) |
| `retry` | Reintentos con backoff mientras una dependencia no está lista |
