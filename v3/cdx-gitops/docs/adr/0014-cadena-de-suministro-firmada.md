# ADR-0014: Cadena de suministro firmada (SBOM + cosign + verificación en admisión)

- **Estado:** Aceptada
- **Fecha:** 2026-12-10
- **Decisores:** equipo de plataforma

## Contexto

Escanear imágenes en el pipeline no basta: alguien puede desplegar una imagen que no pasó
por él, o sobrescribir una etiqueta en el registro. Necesitamos garantizar que lo que se
ejecuta es exactamente lo que se construyó y verificó.

## Decisión

- Cada imagen de `main` se escanea (Trivy), se genera su **SBOM** (CycloneDX) y se **firma**
  con cosign; el SBOM se adjunta como **atestación firmada**.
- Todo se hace y se despliega **por digest** (`repo:tag@sha256:…`).
- Las releases **reetiquetan** la imagen existente (sin recompilar) y verifican la firma antes de la PR a pro.
- En el clúster, Kyverno `verifyImages` exige firma y SBOM para las imágenes del registro
  interno (Audit → Enforce).
- Laboratorio: par de claves cosign en Vault, sin Rekor. Producción: KMS o *keyless*.

## Alternativas consideradas

- **Solo escaneo en el pipeline:** no protege de despliegues que se lo saltan ni de etiquetas sobrescritas.
- **Notary v2 / Notation:** estándar alternativo de firma OCI; cosign tiene más adopción en el ecosistema Kubernetes y Kyverno lo soporta de forma nativa.
- **ImagePolicyWebhook propio:** más trabajo y mantenimiento que una política de Kyverno.

## Consecuencias

- Integridad de extremo a extremo: compilado → escaneado → firmado → verificado en admisión.
- Respuesta rápida a CVE nuevas consultando los SBOM.
- Gestión de claves crítica (rotación, custodia); Kyverno necesita acceso al registro.
