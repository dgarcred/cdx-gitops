# Rotar un secreto y ver cómo llega al pod

```bash
ROOT=$(jq -r .root_token bootstrap/.vault-init.json)
kubectl -n vault exec vault-0 -- env VAULT_TOKEN=$ROOT vault kv put secret/cdx/dev/demo-app/db username=demo_dev password=nueva-$(date +%s)

# 1. ESO sincroniza según refreshInterval (1h). Para forzarlo:
kubectl -n payments-dev annotate externalsecret demo-app-db force-sync=$(date +%s) --overwrite
kubectl -n payments-dev get secret demo-app-db -o jsonpath='{.data.password}' | base64 -d; echo

# 2. El pod NO ve el cambio: las variables de entorno se leen al arrancar.
kubectl -n payments-dev rollout restart deploy/demo-app
```

Preguntas para pensar (y para la entrevista):
- ¿Cómo automatizarías el reinicio? → Stakater **Reloader** (anotación en el Deployment) o montar el secreto como volumen y que la app lo relea.
- ¿Y si el secreto es de base de datos? → **Secretos dinámicos** de Vault (motor `database`): credenciales efímeras con TTL; ESO las pide con un generador `VaultDynamicSecret`.
- ¿Quién puede leer qué? → Política de Vault por equipo y entorno (`cdx/dev/payments/*`), y un SecretStore por namespace en vez de un ClusterSecretStore compartido.
