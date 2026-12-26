---
name: validar
description: Ejecuta en local las comprobaciones de la CI de cdx-gitops (YAML, dependencias de charts, helm lint, tests, render, kubeconform, Kyverno, Trivy). Úsala antes de dar por terminado un cambio en charts/, envs/, platform/ o workloads/, antes de abrir una PR, o cuando la CI falle.
allowed-tools: Bash(.claude/skills/validar/scripts/validar.sh)
---

Desde la raíz del repositorio, ejecuta:

```bash
.claude/skills/validar/scripts/validar.sh
```

- **FALLO**: corrige la causa y vuelve a ejecutar. No relajes una política, un schema ni un test para que pase; si crees que la regla está mal, explícalo y pregunta.
- **OMITIDO**: falta la herramienta en esta máquina. Dilo en el resumen: esa parte solo la comprobará la CI.
- Si falla `dependencias`, ejecuta `./scripts/build-chart-deps.sh`.

Termina con una línea por comprobación fallida u omitida. Si todo pasa, basta con decirlo.
