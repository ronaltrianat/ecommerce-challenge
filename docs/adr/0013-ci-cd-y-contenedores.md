# ADR-0013: CI/CD y contenerización

* Estado: Aceptada
* Fecha: 2026-12-20

## Contexto
El entregable debe poder levantarse con un comando y su calidad debe comprobarse sin depender de la máquina de quien lo evalúa. Hay un backend Java, un frontend Angular y una base de datos.

## Decisión
**Contenedores.** Imagen del API multi-etapa (`eclipse-temurin:25-jdk` compila y divide el jar en capas; `25-jre` ejecuta) como usuario sin privilegios (uid 10001). Imagen web: `node:24-alpine` compila; `nginx-unprivileged` sirve la SPA, hace de proxy de `/api` (mismo origen, sin CORS) y añade cabeceras de seguridad. Ambas aplican las actualizaciones del sistema al construirse. `docker-compose.yml` orquesta `db` → `api` → `web`, cada uno con *healthcheck* y `depends_on: service_healthy`, así que `up --wait` solo termina cuando todo responde.

**Healthcheck sin `curl`.** La imagen JRE no trae `curl` ni `wget`, y instalarlos solo para esto amplía la superficie de ataque. El healthcheck es una clase Java mínima, precompilada en la etapa de build, que consulta `/actuator/health/readiness`.

**GitHub Actions.** `ci.yml` ejecuta en paralelo backend (`./mvnw verify`, que ya incluye pruebas, ArchUnit, contrato, JaCoCo, Checkstyle y SpotBugs), frontend (lint, formato, pruebas, build, deriva del cliente generado), escaneo de secretos y, después de ambos, e2e con Playwright contra el compose real y construcción de las imágenes con Trivy. `release.yml` publica las imágenes en GHCR y crea el Release al empujar un tag `vX.Y.Z`. CodeQL (Java y TypeScript) y Dependabot (Maven, npm, Docker, Actions) corren aparte.

**Un solo comando de calidad.** Todo lo que garantiza calidad en el backend está atado a `verify`: lo que pasa en local es lo que pasa en CI.

## Consecuencias
* (+) Reproducible: un clon limpio y `docker compose up --build` bastan; el e2e de CI ejercita ese mismo compose.
* (+) Las vulnerabilidades de las imágenes base se detectan (Trivy) y se corrigen con actualizaciones al construir; ya ocurrió en la primera ejecución real.
* (−) La primera construcción tarda unos 6 minutos en frío (dependencias de Maven y npm). Las capas y la caché de Maven en BuildKit lo reducen en las siguientes.
* (−) Trivy puede fallar un día por un CVE nuevo en la imagen base aunque el código no cambie; es una señal deseada, no un defecto.
* No se despliega a ningún entorno: el alcance termina en imágenes publicadas.
