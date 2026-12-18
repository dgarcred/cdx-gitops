## Qué cambia

<!-- Breve: qué y por qué -->

## Tipo

- [ ] Despliegue / promoción de un servicio
- [ ] Alta de servicio o equipo
- [ ] Cambio de golden path (charts) → versión subida
- [ ] Cambio de plataforma (herramienta, política) → ADR si es una decisión nueva

## Comprobaciones

- [ ] CI en verde (lint, unittest, kubeconform, Kyverno)
- [ ] He revisado el render (`./scripts/render.sh <env> <app>`)
- [ ] Sin secretos en el diff
- [ ] Si afecta a pro: hay plan de vuelta atrás (`git revert`)
