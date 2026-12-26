# Laboratorio de seguridad · DevSecOps, hardening y CKS

Complemento de [`LAB-v2.md`](LAB-v2.md). Recorre los controles de seguridad de toda la cadena
(código → pipeline → registro → clúster → ejecución) y sirve de práctica para la **CKS**.
La visión general está en [`docs/13-seguridad.md`](docs/13-seguridad.md).

## Recorrido

Los cuatro primeros bloques no necesitan la plataforma arrancada.

| # | Qué | Tiempo | Necesita |
|---|---|---|---|
| 1 | **Cadena de suministro a mano**: Trivy, SBOM, cosign sign/verify/attest | 30 min | Docker, `trivy` y `cosign` |
| 2 | **Clúster cks**: crearlo endurecido, verificar cifrado de etcd y auditoría | 25 min | kind |
| 3 | **kube-bench**: ejecutar, leer y remediar un FAIL editando el static pod | 25 min | clúster cks |
| 4 | **PSA + NetworkPolicy** (D1 y D10 de los simulacros) | 25 min | clúster cks |
| 5 | **Pipeline DevSecOps** completo en la plataforma (opcional) | 1 h | plataforma arrancada, `demo-app` y `jenkins-shared-library` |

### 1. Cadena de suministro a mano (30 min)

Sigue `security/supply-chain/README.md`. Instala las herramientas si no las tienes:

```bash
# macOS: brew install trivy cosign hadolint gitleaks
# Linux: binarios de las releases de GitHub de cada proyecto
trivy --version && cosign version
```

Al terminar deberías tener clara la diferencia entre escaneo, SBOM, firma y
atestación; por qué se firma y se despliega por digest; qué hace `cosign tree`.

### 2–4. Clúster cks (1 h 15 min)

```bash
cd security
./cluster/create-cks-cluster.sh            # crea kind-cks (no toca la plataforma)
```

Después: `cluster/README.md` → `kube-bench/README.md` → `CKS-DRILLS.md` (D1, D10, D11, D12).
Cronométrate en los simulacros.

Si kind falla al crear el clúster endurecido por el formato de `extraArgs` (depende de la
versión de kubeadm), lee el comentario dentro del script: hay que pasar a formato lista.

### 5. Pipeline DevSecOps en la plataforma (opcional)

1. Prepara el registro y comprueba los charts:
   ```bash
   ./bootstrap/00-kind-cluster.sh           # idempotente: configura el registro kind-registry:5000 en los nodos
   ./scripts/build-chart-deps.sh
   helm unittest charts/golden-paths/web-service
   ```
2. Claves de firma y Vault:
   ```bash
   cd bootstrap && COSIGN_PASSWORD=<elige-una> cosign generate-key-pair && cd ..
   ./bootstrap/04-vault-configure.sh        # también guarda las claves de cosign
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
   cosign verify --key bootstrap/cosign.pub --insecure-ignore-tlog \
     --allow-http-registry --allow-insecure-registry localhost:5001/demo-app:1.0.0
   cosign tree --allow-http-registry --allow-insecure-registry localhost:5001/demo-app:1.0.0
   ```

---

## Problemas frecuentes

| Pieza | Riesgo | Qué hacer |
|---|---|---|
| Job DSL con fuente `github` y `buildStrategies` | Sintaxis según la versión de los plugins | Logs de `jenkins-0`; *Manage Jenkins → Configuration as Code*; como último recurso, crea el Multibranch a mano |
| `cosign` en el registro HTTP | Flags según la versión de cosign | `cosign sign --help`; la versión fijada es v2.4.1 |
| Kyverno `verifyImages` con registro HTTP | Necesita `allowInsecureRegistry` | Ya está en los values de Kyverno; revisa los logs del admission controller |
| `buildctl --metadata-file` y extracción del digest | Formato del fichero | `cat buildkit-metadata.json` en el workspace del build |
| Trivy config sobre los manifiestos renderizados | Puede marcar como HIGH algo del golden path | Es un buen ejercicio: corrige el chart o documenta la excepción en `.trivyignore` |
| Clúster cks endurecido | Formato de `extraArgs` de kubeadm | Comentario en `create-cks-cluster.sh` |
| NetworkPolicy en kind | Depende de la versión de kind | Comprobación en `network-policies/README.md`; si no se aplican, instala Calico |
