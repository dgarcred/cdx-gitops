# Seguridad: laboratorio práctico (y preparación CKS)

Dos entornos:
- **Plataforma (`kind-cdx`)**: la seguridad ya está integrada (pipeline DevSecOps, firma,
  PSA restricted, Kyverno, Vault, mTLS). Aquí la **compruebas y la explicas**.
- **Clúster `cks` (`kind-cks`)**: pequeño y desechable, para **romper y endurecer** como en
  el examen. Créalo con `cluster/create-cks-cluster.sh`.

| Carpeta | Tema | Dominio CKS |
|---|---|---|
| `cluster/` | Auditoría del API server, cifrado de Secrets en etcd, flags del plano de control | Cluster Setup / Hardening |
| `kube-bench/` | CIS Kubernetes Benchmark: ejecutar, leer, remediar | Cluster Setup |
| `rbac/` | Mínimo privilegio, ServiceAccounts, tokens | Cluster Hardening |
| `network-policies/` | Denegar por defecto, DNS, flujos permitidos | Cluster Setup |
| `pod-security/` | Pod Security Admission, securityContext, contenedores inmutables | Microservice Vulnerabilities |
| `seccomp/`, `apparmor/` | Limitar syscalls y accesos del proceso | System Hardening |
| `supply-chain/` | Trivy, SBOM, cosign, verificación en admisión | Supply Chain Security |
| `runtime/` | Falco, inmutabilidad, RuntimeClass/gVisor | Monitoring, Logging & Runtime |

Empieza por [`CKS-DRILLS.md`](CKS-DRILLS.md) y por la visión general en
[`docs/13-seguridad.md`](../docs/13-seguridad.md).
