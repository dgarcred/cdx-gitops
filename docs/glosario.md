# Glosario

| Término | Significado |
|---|---|
| **ADR** | Architecture Decision Record: documento corto con una decisión, su contexto y sus consecuencias |
| **Ambient (Istio)** | Modo de Istio sin sidecars: ztunnel por nodo (L4) y waypoints opcionales (L7) |
| **App of Apps** | Una Application de Argo CD que despliega otras Applications |
| **ApplicationSet** | Generador de Applications a partir de listas, carpetas o ficheros de Git, clústeres… |
| **AppProject** | Frontera de seguridad en Argo CD: repos, destinos, recursos y roles permitidos |
| **Build once, deploy many** | Construir el artefacto una vez y promocionar el mismo entre entornos |
| **ClusterSecretStore / SecretStore** | Conexión de ESO con un proveedor de secretos (clúster / namespace) |
| **DORA** | Métricas de entrega: frecuencia de despliegue, lead time, tasa de fallos, tiempo de recuperación |
| **Drift** | Diferencia entre lo declarado en Git y lo que hay en el clúster |
| **ESO** | External Secrets Operator |
| **ExternalSecret** | Recurso que pide a ESO un secreto de un proveedor y crea un Secret |
| **Gateway API** | API estándar de Kubernetes para tráfico (sustituye a Ingress) |
| **Golden path** | Camino recomendado y soportado para hacer algo; cumple el estándar por defecto |
| **HBONE** | Protocolo (HTTP CONNECT sobre mTLS) que usa Istio ambient entre ztunnels |
| **HTTPRoute** | Regla de enrutamiento HTTP de Gateway API |
| **JCasC** | Jenkins Configuration as Code |
| **Job DSL** | Plugin para definir jobs de Jenkins como código Groovy |
| **Library chart** | Chart de Helm que solo aporta plantillas reutilizables |
| **Multi-source** | Application de Argo CD con varias fuentes (p. ej. chart + values) |
| **Multibranch Pipeline** | Job de Jenkins que crea un pipeline por rama, PR o etiqueta |
| **ReferenceGrant** | Autorización de Gateway API para referencias entre namespaces |
| **Secret zero** | La primera credencial necesaria para obtener las demás |
| **SemVer** | Versionado semántico MAYOR.MENOR.PARCHE |
| **Shared library** | Código Groovy reutilizable por todos los pipelines de Jenkins |
| **SPIFFE** | Estándar de identidad de workloads que usa Istio (`spiffe://cluster.local/ns/x/sa/y`) |
| **Sync wave** | Orden de sincronización en Argo CD (anotación numérica) |
| **Trunk-based development** | Ramas cortas que se integran pronto en `main`, siempre desplegable |
| **Unseal** | Desprecintar Vault: cargar la clave maestra en memoria para poder descifrar los datos |
| **Waypoint** | Proxy L7 opcional de Istio ambient para un namespace o servicio |
| **ztunnel** | Proxy L4 por nodo de Istio ambient: mTLS y autorización L4 |
