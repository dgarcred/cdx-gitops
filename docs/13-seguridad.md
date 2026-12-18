# 13 · Seguridad de la plataforma

## Defensa en profundidad

Ningún control es suficiente solo. La plataforma pone controles en **cada etapa**, de
forma que si uno falla, el siguiente lo detiene.

```text
 CÓDIGO ──▶ BUILD ──▶ REGISTRO ──▶ GIT (GitOps) ──▶ ADMISIÓN ──▶ EJECUCIÓN ──▶ RED
   │          │          │             │                │             │            │
 gitleaks   trivy fs   firma        PR + CODEOWNERS   PSA restricted securityContext mTLS (ztunnel)
 hadolint   trivy cfg  SBOM         CI: kubeconform,  Kyverno:       seccomp       AuthorizationPolicy
 SAST       tests      digest       Kyverno CLI,      recursos, root, Falco         NetworkPolicy
            trivy img  atestación   trivy config,     latest, firmas  inmutable     Gateway (único
                                    orden promoción                                 punto de entrada)
                      ── Identidad y secretos: Vault + ESO, SA por servicio, tokens cortos ──
                      ── Clúster: CIS (kube-bench), auditoría, cifrado de etcd, RBAC mínimo ──
```

## Controles por capa

| Capa | Amenaza | Control | Dónde |
|---|---|---|---|
| Código | Credenciales en el repo | gitleaks (CI + pre-commit) | `secretScan`, `.pre-commit-config.yaml` |
| Código | Dependencias vulnerables | Trivy fs (SCA) | `dependencyScan` |
| Código | Dockerfile inseguro (root, versiones sin fijar) | hadolint + Trivy config | `lintDockerfile`, `dependencyScan` |
| Build | Imagen con CVE críticas | Trivy image como quality gate | `scanImage` |
| Build | No saber qué contiene la imagen | SBOM CycloneDX | `sbom` |
| Registro | Imagen manipulada o sustituida | Firma cosign + referencia por digest | `cosign.signAndAttest`, chart `image.digest` |
| GitOps | Cambios no revisados o saltarse entornos | PR + CODEOWNERS + `check-promotion-order.sh` | ADR-0013 |
| GitOps | Manifiestos inseguros | Kyverno CLI + Trivy config en la CI de la PR | `chartPipeline` |
| Admisión | Pods privilegiados o como root | Pod Security Admission `restricted` | ApplicationSet (etiquetas de namespace) |
| Admisión | Incumplir el estándar | Kyverno (recursos, etiquetas, latest, registros) | `platform/manifests/kyverno-policies` |
| Admisión | Imágenes sin firmar | Kyverno `verifyImages` | `security/supply-chain/verify-images.yaml` |
| Ejecución | Escalada dentro del contenedor | securityContext: non-root, sin capabilities, sin escalada, seccomp | golden path |
| Ejecución | Comportamiento anómalo | Falco | `platform/apps-optional/70-falco.yaml` |
| Red | Tráfico en claro / suplantación | mTLS e identidad SPIFFE (Istio ambient) | ADR-0007 |
| Red | Movimiento lateral | AuthorizationPolicy / NetworkPolicy, denegar por defecto | `examples/istio`, `security/network-policies` |
| Red | Exposición no controlada | Gateway único, `allowedRoutes`, ReferenceGrant | `platform/manifests/gateway` |
| Identidad | Secretos estáticos en el clúster | Vault + ESO con auth/kubernetes | ADR-0005 |
| Identidad | Tokens de SA robados | `automountServiceAccountToken: false`, tokens con caducidad | golden path |
| Clúster | Configuración insegura | kube-bench (CIS) | `security/kube-bench` |
| Clúster | Secrets legibles en etcd | Cifrado en reposo (KMS en producción) | `security/cluster` |
| Clúster | Acciones sin rastro | Auditoría del API server | `security/cluster/audit-policy.yaml` |
| Clúster | Permisos excesivos | RBAC mínimo, revisión de cluster-admin | `security/rbac` |
| CI | Jenkins comprometido | Sin credenciales de clúster, controlador sin builds, credenciales desde Vault, plugins mínimos | ADR-0008 |

## El pipeline DevSecOps (javaServicePipeline)

```text
PR/rama:  secretos → build+tests → [Dockerfile lint ∥ dependencias+IaC ∥ SAST]
main:     … → imagen (digest) → escaneo → SBOM → firma + atestación SBOM → GitOps dev → PR a pre
tag:      retag por digest (sin recompilar) → verificar firma → PR a pro
```

Principios: **fallar pronto** (lo barato primero), **escanear lo que se despliega**
(por digest), **firmar lo que se ha verificado** y **verificar en la admisión** (no fiarse
solo del pipeline: alguien podría desplegar saltándoselo).

## Estándares y marcos de referencia

| Marco | Qué aporta | Cómo lo aplicamos |
|---|---|---|
| **CIS Kubernetes Benchmark** | Configuración segura de clúster y nodos | kube-bench; Compliance Operator en OpenShift |
| **NSA/CISA Kubernetes Hardening Guide** | Guía de hardening de referencia | PSA, RBAC, red, auditoría, cifrado |
| **Pod Security Standards** | Perfiles privileged/baseline/restricted | `restricted` en todos los namespaces de servicios |
| **SLSA** | Integridad de la cadena de suministro (procedencia, builds aislados, firma) | Builds efímeros, firma, SBOM, digest |
| **OWASP Top 10 CI/CD Security Risks** | Riesgos de los pipelines | Credenciales mínimas, PR obligatorias, CI sin acceso al clúster |
| **OpenSSF Scorecard** | Buenas prácticas de repositorios | Protección de ramas, dependencias fijadas, revisión |
| **ENS (Esquema Nacional de Seguridad)** y **NIS2** | Obligaciones en sector público y entidades esenciales | Trazabilidad (Git, auditoría), control de acceso, cifrado, gestión de vulnerabilidades |

## Qué haría distinto en producción

- Claves de firma en un **KMS** (cosign con `awskms://`, `gcpkms://`, `hashivault://`) o firma *keyless* (OIDC + Fulcio + Rekor).
- **KMS v2** para el cifrado de etcd; **auto-unseal** de Vault; root token revocado.
- Políticas de Kyverno en **Enforce** tras el periodo de auditoría; `verifyImages` obligatorio.
- **Escaneo continuo** en el clúster (Trivy Operator: VulnerabilityReports de lo que ya corre).
- Alertas de Falco a un SIEM; auditoría del API server centralizada.
- Imágenes base mínimas (distroless/Chainguard/UBI-micro) y renovadas automáticamente.
- En OpenShift: SCC `restricted-v2`, Compliance Operator, ACS (StackRox) para políticas, vulnerabilidades y runtime.

## Laboratorio

Ejercicios en [`security/`](../security/) y simulacros CKS en [`security/CKS-DRILLS.md`](../security/CKS-DRILLS.md).
