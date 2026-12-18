# 11 · Preguntas y respuestas (preparación de entrevista)

Respuestas cortas, en primera persona, apoyadas en esta plataforma. Léelas en voz alta.

## Plataforma y GitOps

**¿Cómo organizarías el despliegue de herramientas y aplicaciones con Argo CD?**
> Con App of Apps y dos árboles: uno de plataforma, con un AppProject que puede crear
> recursos de clúster, y otro de negocio con un AppProject por equipo limitado a sus
> namespaces. Las herramientas se ordenan por olas (CRDs → operadores → configuración →
> consumidores). Para que las olas esperen de verdad, configuro el health check del recurso
> Application en Argo CD. A mano solo hago el bootstrap: clúster, Argo CD una vez, la raíz
> e inicializar Vault.

**¿Qué no se puede hacer con GitOps?**
> Lo que crea la propia base: el clúster, la primera instalación de Argo CD y las claves
> maestras de Vault. Lo minimizo, lo documento como runbook y en producción lo resuelvo con
> Terraform y auto-unseal con KMS.

**¿Cómo das de alta un servicio nuevo?**
> Con un catálogo en Git: una carpeta por servicio y entorno con un `app.yaml` (equipo,
> golden path, versión del estándar) y sus values. Un ApplicationSet con el generador de
> ficheros de Git crea las Applications. Dar de alta un servicio es una PR.

**¿Cómo promocionas entre entornos?**
> Build once, deploy many: la misma imagen. dev se actualiza automáticamente desde main; a
> pre y pro se promociona por Pull Request en el repo de configuración, que es la
> aprobación y queda auditada. Pro tiene sincronización manual y ventanas de cambio.

## Helm y estandarización

**¿Cómo estandarizarías los charts de muchos microservicios?**
> Con library charts y golden paths. Una librería con convenciones (nombres, etiquetas,
> validaciones), otra con los objetos estándar, y charts arquetipo (web-service, worker,
> cronjob) con buenos valores por defecto y un `values.schema.json` como contrato. El
> servicio solo declara lo que le diferencia. Los golden paths se versionan y cada
> entorno fija la versión que usa.

**¿Cómo pruebas un chart?**
> En CI: `helm lint` con chart-testing, tests unitarios con helm-unittest, render de todos
> los servicios reales, validación de schemas con kubeconform (incluidas CRDs) y las
> políticas de Kyverno con su CLI. Así un error sale en la PR, no en el clúster.

## Secretos

**¿Cómo gestionas los secretos?**
> En Vault, y External Secrets Operator los materializa como Secrets de Kubernetes. ESO se
> autentica con su ServiceAccount (auth/kubernetes), sin tokens estáticos. En Git solo hay
> referencias. Convención de rutas por entorno y servicio; en multi-equipo, un SecretStore
> por namespace con un rol de Vault por equipo.

**¿ESO o el injector de Vault?**
> ESO por portabilidad: todo consume Secrets y no hay que cambiar las aplicaciones. El
> injector evita que el secreto pase por etcd pero añade un sidecar por pod. Con ESO cifro
> etcd y limito el RBAC.

## Networking

**¿Por qué Gateway API y no Ingress?**
> Ingress está congelado y la funcionalidad avanzada dependía de anotaciones propietarias.
> Gateway API es el estándar: pesos, cabeceras y redirecciones en la especificación, y
> separación de roles (la plataforma gestiona el Gateway; los equipos, sus HTTPRoutes),
> con ReferenceGrant para el acceso entre namespaces.

**¿Sidecar o ambient en Istio?**
> Ambient para empezar: mTLS e identidad en todo el tráfico con un ztunnel por nodo, sin
> sidecars, sin reiniciar pods y con menos recursos. Solo donde hace falta L7 (rutas,
> reintentos, autorización por método) despliego un waypoint.

## Jenkins

**¿Cómo diseñarías el CI de un microservicio Java?**
> Multibranch con una plantilla de la shared library. En PR: build y tests. En main: imagen
> con BuildKit, escaneo con Trivy como quality gate y commit de la nueva versión en el repo
> GitOps para dev. En una etiqueta de release: PR de promoción a pre. Agentes efímeros en
> Kubernetes con un contenedor por herramienta. Jenkins no tiene credenciales del clúster.

**¿Qué es una shared library y cómo la estructuras?**
> Código Groovy versionado que comparten todos los pipelines: `vars/` con plantillas
> completas y pasos reutilizables, `src/` con clases y `resources/` con los pod templates.
> Los Jenkinsfile quedan en dos líneas. Se versiona con etiquetas y los servicios críticos
> fijan versión.

**¿Cómo gestionas Jenkins como código?**
> Desplegado con Helm desde Argo CD, configurado con JCasC, jobs con Job DSL dentro de
> JCasC, credenciales desde Vault vía ESO y nada configurado a mano. Si se pierde el
> controlador, se reconstruye desde Git.

**Declarativo o scripted?**
> Declarativo para los Jenkinsfile: estructura fija, validación y legibilidad. Groovy
> imperativo solo dentro de la shared library o de bloques `script`.

**¿Cómo proteges los secretos en un pipeline?**
> `withCredentials` y comillas simples en `sh` para que los expanda el shell y Jenkins los
> enmascare; nunca interpolación Groovy. Credenciales de mínimo privilegio, con origen en Vault.

## Llegas como único DevOps a un equipo nuevo, ¿qué haces?

> Primero escucho y hago inventario: cómo construyen y despliegan hoy y qué duele. Después
> monto la ruta recomendada completa con un servicio piloto: plantilla de repo, pipeline
> común, chart golden path y GitOps, y lo documento con ADR. Luego extiendo poco a poco,
> empezando por los equipos más receptivos, y añado los controles automáticos (políticas
> en Audit y luego Enforce, quality gates). El estándar tiene que ser el camino más cómodo.
> Mido con DORA y la adopción de los golden paths.


## Promoción entre entornos

**¿Cómo promocionas entre entornos con merge requests?**
> Repo de configuración con una sola rama y una carpeta por entorno; nada de una rama por
> entorno porque divergen. dev se actualiza con un commit directo del CI; a pre y pro se
> llega por PR. Jenkins abre la PR a pre tras cada build de main, y una etiqueta de release
> reetiqueta la misma imagen, verifica su firma y abre la PR a pro. La CI valida cada PR,
> incluido que la versión haya pasado por el entorno anterior; CODEOWNERS decide quién
> aprueba y pro se sincroniza a mano en ventana de cambios. Rollback: git revert.

**¿Qué dispara cada pipeline?**
> PR en el servicio: validación sin publicar. Merge a main: imagen, escaneo, SBOM, firma,
> despliegue en dev y PR a pre. Tag vX.Y.Z: retag y PR a pro. PR en el repo GitOps: CI de
> configuración como check obligatorio. Merge en el repo GitOps: Argo CD. En producción por
> webhook; en mi laboratorio, por escaneo periódico del Multibranch.

## Seguridad

**¿Qué etapas de seguridad pones en un pipeline?**
> Secretos con gitleaks al principio; después, build y tests; en paralelo hadolint,
> dependencias con Trivy y SAST. En main: imagen, escaneo de la imagen por digest como
> quality gate, SBOM en CycloneDX, firma con cosign y el SBOM como atestación firmada. Y lo
> verifico otra vez en la admisión con Kyverno: no me fío solo del pipeline.

**¿Por qué desplegar por digest?**
> Porque una etiqueta se puede sobrescribir; el digest identifica el contenido exacto. Lo que
> se escanea, se firma y se despliega es la misma imagen bit a bit.

**¿Cómo endurecerías un clúster?**
> Empiezo midiendo con kube-bench contra el CIS Benchmark y priorizo: auditoría del API
> server, cifrado de Secrets en etcd (KMS en producción), RBAC mínimo y sin tokens montados
> por defecto, Pod Security Admission restricted, NetworkPolicies de denegar por defecto,
> seccomp RuntimeDefault, y detección en tiempo de ejecución con Falco. En OpenShift, el
> Compliance Operator y SCC restricted-v2.

**¿PSA o Kyverno?**
> Los dos: PSA es nativo y cubre los perfiles estándar; Kyverno cubre lo que PSA no
> (recursos, etiquetas, registros, firmas) y además puede mutar y generar. Defensa en profundidad.

**¿Cómo gestionarías una CVE crítica nueva (tipo Log4Shell)?**
> Consulto los SBOM para saber qué imágenes la contienen, priorizo por exposición (lo que
> está detrás del Gateway primero), actualizo la dependencia o la imagen base, el pipeline
> reconstruye, escanea y firma, y promociono por el flujo normal acelerado. Mientras tanto,
> mitigaciones: AuthorizationPolicy/WAF y reglas de Falco para detectar explotación.

**¿Te estás preparando la CKS?**
> Sí, después de la CKA. Tengo un clúster de práctica donde ejecuto kube-bench, configuro
> auditoría y cifrado de etcd, PSA, NetworkPolicies, seccomp y AppArmor, y en mi plataforma
> de laboratorio tengo la cadena de suministro firmada y Falco.
