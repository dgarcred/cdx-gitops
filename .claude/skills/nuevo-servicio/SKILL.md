---
name: nuevo-servicio
description: Da de alta un servicio en el catálogo (envs/dev, pre y pro)
argument-hint: "<servicio> <equipo> <web-service|worker|cronjob>"
arguments: [servicio, equipo, golden_path]
disable-model-invocation: true
---

Da de alta un servicio en el catálogo.

- Servicio: $servicio
- Equipo: $equipo
- Golden path: $golden_path

## 1. Reúne lo que falta

Si falta alguno de los tres datos, pregúntalo. Pregunta también, en una sola vez, lo que no se haya dicho:

- repositorio y etiqueta de la imagen (la etiqueta debe existir; `0.0.0` solo sirve como marcador hasta el primer build de Jenkins)
- secretos que necesita
- `web-service`: puerto, rutas de readiness y liveness, y si se expone por el Gateway
- `cronjob`: horario (`schedule`)

No inventes los endpoints de las probes: si no son reales, el pod nunca estará Ready.

## 2. Crea los ficheros

`app.yaml` y `values.yaml` en `envs/dev/$servicio/`, `envs/pre/$servicio/` y `envs/pro/$servicio/`. Toma `envs/*/demo-app/` como modelo de formato y `charts/golden-paths/$golden_path/values.yaml` como lista de opciones válidas. Escribe solo lo que se aparte de los valores por defecto.

- Hostname: `$servicio-<env>.localtest.me`
- pro, salvo en `cronjob`: `replicaCount` de 2 o más y `pdb.enabled: true`

Si no existe `workloads/projects/$equipo.yaml`, créalo a partir de `payments.yaml` cambiando el nombre, la descripción, el destino (`$equipo-*`) y las políticas de los roles.

## 3. Comprueba

Ejecuta la skill `validar` y revisa el resultado de `./scripts/render.sh pro $servicio`.

## 4. Entrega

No hagas commit ni push. Resume lo creado y recuerda lo que queda a mano:

- los comandos `vault kv put secret/cdx/<env>/$servicio/<nombre> ...` de cada secreto, con los valores en blanco
- el `multibranchPipelineJob` en el bloque `04-jobs` de `platform/values/jenkins.yaml`
- que, al llegar a `main`, dev y pre se despliegan solos y pro espera un sync manual
