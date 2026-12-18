# Laboratorio de seguridad · DevSecOps, hardening y CKS

Complemento de `LAB-v2.md`. Objetivo para mañana: **demostrar que sabes aplicar seguridad**
en toda la cadena (código → pipeline → registro → clúster → ejecución) y que te estás
preparando la **CKS** con práctica real.

## Novedades de la v3

| Área | Qué hay nuevo | Dónde |
|---|---|---|
| Promoción | Estrategia por PR, disparadores, orden de promoción como código | `cdx-gitops/docs/12-promocion-entre-entornos.md`, ADR-0013 |
| Pipeline | gitleaks, hadolint, Trivy (SCA, IaC, imagen), SBOM, firma y atestación con cosign, retag sin recompilar | `jenkins-shared-library/vars/` |
| Jenkins | Fuente GitHub con PRs y tags (estado del build en la PR), credenciales de cosign desde Vault | `platform/values/jenkins.yaml` |
| Charts | `image.digest` (referencia inmutable), versión 0.2.0 + CHANGELOG | `charts/` |
| Admisión | PSA `restricted` en los namespaces de servicios, Kyverno `verifyImages` | ApplicationSet, `security/supply-chain/` |
| CI de cdx-gitops | Secretos, orden de promoción, Trivy config | `chartPipeline`, `.github/workflows/ci.yaml` |
| Hardening y CKS | Clúster `cks` con auditoría y cifrado de etcd, kube-bench, RBAC, NetworkPolicy, seccomp, AppArmor, Falco, 20 simulacros | `cdx-gitops/security/` |
| Docs | Seguridad, preguntas de entrevista ampliadas, ADR-0014 y 0015 | `cdx-gitops/docs/` |

---

## Plan para esta tarde (jueves)

Prioridad por **valor en la entrevista ÷ tiempo**. Lo de arriba no necesita la plataforma arrancada.

| # | Qué | Tiempo | Necesita |
|---|---|---|---|
| 1 | **Cadena de suministro a mano**: Trivy, SBOM, cosign sign/verify/attest | 30 min | Solo Docker + `trivy` + `cosign` |
| 2 | **Clúster cks**: crear endurecido, verificar cifrado de etcd y auditoría | 25 min | kind |
| 3 | **kube-bench**: ejecutar, leer, remediar un FAIL editando el static pod | 25 min | clúster cks |
| 4 | **PSA + NetworkPolicy** (D1 y D10 de los simulacros) | 25 min | clúster cks |
| 5 | **Leer** `docs/12`, `docs/13` y la parte nueva de `docs/11` en voz alta | 30 min | — |
| 6 | *Opcional:* pipeline DevSecOps completo en la plataforma | 1 h | plataforma v2 arrancada |

> Si solo tienes una hora: 1 + 5. Poder explicar la cadena firmada y la promoción por PR
> vale más en la entrevista que tener todo desplegado.

### 1. Cadena de suministro a mano (30 min)

Sigue `cdx-gitops/security/supply-chain/README.md`. Instala las herramientas si no las tienes:

```bash
# macOS: brew install trivy cosign hadolint gitleaks
# Linux: binarios de las releases de GitHub de cada proyecto
trivy --version && cosign version
```

Qué tienes que poder explicar al terminar: diferencia entre escaneo, SBOM, firma y
atestación; por qué se firma y se despliega por digest; qué hace `cosign tree`.

### 2–4. Clúster cks (1 h 15 min)

```bash
cd cdx-gitops/security
./cluster/create-cks-cluster.sh            # crea kind-cks (no toca la plataforma)
```

Después: `cluster/README.md` → `kube-bench/README.md` → `CKS-DRILLS.md` (D1, D10, D11, D12).
Cronométrate en los simulacros.

Si kind falla al crear el clúster endurecido por el formato de `extraArgs` (depende de la
versión de kubeadm), lee el comentario dentro del script: hay que pasar a formato lista.

### 6. Pipeline DevSecOps en la plataforma (opcional)

1. Actualiza los repos con la v3 (sustituye `CHANGE_ME` igual que en la v2) y:
   ```bash
   cd cdx-gitops
   ./bootstrap/00-kind-cluster.sh           # idempotente: añade la entrada del registro kind-registry:5000 a los nodos
   ./scripts/pin-chart-versions.sh --only-unpinned
   ./scripts/build-chart-deps.sh            # los charts pasan a 0.2.0
   helm unittest charts/golden-paths/web-service
   git add -A && git commit -m "feat: v3 seguridad y promoción por PR" && git push
   ```
2. Claves de firma y Vault:
   ```bash
   cd bootstrap && COSIGN_PASSWORD=<elige-una> cosign generate-key-pair && cd ..
   ./bootstrap/04-vault-configure.sh        # ahora también guarda las claves de cosign
   kubectl -n jenkins get externalsecret jenkins-cosign   # SecretSynced
   ```
   (Si Jenkins ya estaba arrancado, reinícialo para que monte el nuevo Secret:
   `kubectl -n jenkins rollout restart statefulset jenkins`.)
3. Política de firmas: pega `bootstrap/cosign.pub` en `security/supply-chain/verify-images.yaml`,
   cópiala a `platform/manifests/kyverno-policies/` y haz push (empieza en Audit).
4. Merge a main en demo-app y observa las nuevas etapas: *Secrets scan → Security checks →
   Supply chain (imagen, escaneo, SBOM, firma) → Deploy dev → Promotion PR → pre*.
5. En GitHub, la PR a pre muestra el check de Jenkins (`continuous-integration/jenkins/pr-merge`).
   Configura la protección de `main` en cdx-gitops (Settings → Branches) para que sea obligatorio.
6. Etiqueta `v1.0.0` en demo-app → *Release: Retag → Verify signature → Promotion PR → pro*.
7. Comprueba la firma desde tu máquina:
   ```bash
   cosign verify --key cdx-gitops/bootstrap/cosign.pub --insecure-ignore-tlog \
     --allow-http-registry --allow-insecure-registry localhost:5001/demo-app:1.0.0
   cosign tree --allow-http-registry --allow-insecure-registry localhost:5001/demo-app:1.0.0
   ```

---

## Lo que no he podido probar (revisa primero esto si algo falla)

| Pieza | Riesgo | Qué hacer |
|---|---|---|
| Job DSL con fuente `github` y `buildStrategies` | Sintaxis según la versión de los plugins | Logs de `jenkins-0`; *Manage Jenkins → Configuration as Code*; en el peor caso, crea el Multibranch a mano para practicar |
| `cosign` en el registro HTTP | Flags según la versión de cosign | `cosign sign --help`; la versión fijada es v2.4.1 |
| Kyverno `verifyImages` con registro HTTP | Necesita `allowInsecureRegistry` | Ya está en los values de Kyverno; revisa los logs del admission controller |
| `buildctl --metadata-file` y extracción del digest | Formato del fichero | `cat buildkit-metadata.json` en el workspace del build |
| Trivy config sobre los manifiestos renderizados | Puede marcar como HIGH algo del golden path | Es un buen ejercicio: corrige el chart o documenta la excepción en `.trivyignore` |
| Clúster cks endurecido | Formato de `extraArgs` de kubeadm | Comentario en `create-cks-cluster.sh` |
| NetworkPolicy en kind | Depende de la versión de kind | Comprobación en `network-policies/README.md`; si no se aplican, instala Calico |

---

## Discurso de 1 minuto sobre seguridad (para la entrevista)

> "Aplico defensa en profundidad en toda la cadena. En el pipeline: gitleaks primero, luego
> tests, hadolint y Trivy sobre dependencias e IaC; en main, imagen escaneada por digest
> como quality gate, SBOM en CycloneDX y firma con cosign con el SBOM como atestación. La
> promoción va por PR con la CI validando políticas y el orden de entornos, y las releases
> reutilizan la misma imagen firmada. En el clúster, Pod Security Admission restricted,
> Kyverno para el estándar y para verificar firmas en la admisión, secretos en Vault con
> External Secrets, mTLS con Istio ambient y NetworkPolicies de denegar por defecto. Y lo
> mido: kube-bench contra el CIS Benchmark, auditoría del API server, cifrado de etcd y
> Falco en tiempo de ejecución. Todo esto lo practico en un clúster aparte como preparación
> de la CKS, que es mi siguiente certificación después de la CKA."
