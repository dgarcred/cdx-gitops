# demo-app

Microservicio de ejemplo para el laboratorio CDX.

```bash
curl https://start.spring.io/starter.zip \
  -d type=maven-project -d javaVersion=21 -d dependencies=web \
  -d groupId=com.cdx -d artifactId=demo-app -d name=demo-app -o demo-app.zip
unzip -o demo-app.zip -d .
cp src-snippets/HelloController.java src/main/java/com/cdx/demo_app/
```

- `Jenkinsfile`: usa el golden path de CI `javaServicePipeline` (shared library `cdx-lib`).
- `Dockerfile`: JRE, sin root, `MaxRAMPercentage` para respetar el límite de memoria del contenedor.
- El servicio lee `CDX_ENVIRONMENT` (lo pone el chart) y el usuario de BBDD (de Vault vía ESO).

Flujo: push a una rama → build + tests · merge a `main` → imagen + escaneo + despliegue en dev ·
etiqueta `v1.2.0` → imagen de release + PR de promoción a pre.
