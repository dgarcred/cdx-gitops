---
paths:
  - "envs/**"
---

# Catálogo de servicios

- **No pongas `environment` en `values.yaml`**: lo inyecta el ApplicationSet a partir de la carpeta.
- `team` aparece en `app.yaml` y en `values.yaml` y debe coincidir. Tiene que existir `workloads/projects/<team>.yaml`.
- Promocionar es copiar `image.tag` (y `image.digest`, si existe) del entorno anterior, sin tocar nada más. Orden: dev → pre → pro, una PR por paso. La CI lo comprueba.
- Las diferencias entre entornos (réplicas, `size`, PDB, HPA) son intencionadas: no las iguales al promocionar.
- En pro: al menos 2 réplicas y `pdb.enabled: true`.
- `image.tag` va entre comillas y nunca es `latest`.
- `secrets: [{name: db}]` lee `cdx/<env>/<app>/db` de Vault. Si añades uno, avisa de que hay que crearlo en Vault.
