# Changelog

Formato [Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/); versionado [SemVer](https://semver.org/lang/es/).

> Las versiones `0.x` y `1.0.0` se etiquetaron **después** de construir el sistema, sobre los commits donde cada hito quedó completo; sus fechas son las del día de la entrega.

## [Sin publicar]
### Añadido
- ADR-0015: propuesta de despliegue en AWS.

## [1.0.3] — 2026-12-21
### Corregido
- Login: más logins simultáneos que conexiones en el pool (10) bloqueaban todo el API durante 30 s y devolvían 500. El login ya no retiene una conexión mientras la auditoría pide otra.
- Web: con un `WEB_PORT` distinto de 4200, el login y las demás escrituras respondían 403. nginx conserva ahora el puerto en la cabecera `Host`; el job e2e de CI usa otro puerto para comprobarlo.
- Carrito: se vacía al cerrar sesión; antes lo veía el siguiente usuario que entrara en la misma pestaña.
- Documentación: `promotion_overlap` es 409 (no 422); qué errores no llevan `code`; dónde se usa `@Version`; alcance real del trigger de la bitácora (no cubre `TRUNCATE`).

## [1.0.2] — 2026-12-21
### Añadido
- Video de demostración enlazado en el README (https://youtu.be/4jq3Kp-SFyM).
- `.gitignore`: ignora el video local, los reportes de pruebas, las claves y las variantes de `.env` (se mantiene `.env.example`).

### Corregido
- `docker-compose.yml`: la base de datos se reinicia sola tras reiniciar el equipo (`restart: unless-stopped`).
- README y `docs/demo.md`: nombres de la interfaz («Nuevo pedido», no «Nueva orden») y orden de los casos de descuento.

## [1.0.1] — 2026-12-20
### Corregido
- CI: la acción de Trivy apuntaba a una etiqueta inexistente (`0.28.0` → `v0.36.0`).
- Imágenes Docker: se aplican las actualizaciones de seguridad del sistema al construirlas y se elimina el binario `pebble` sin uso; el escaneo Trivy de ambas imágenes pasa.
- Diagramas Mermaid de `docs/architecture.md` que no renderizaban en GitHub (etiqueta con paréntesis sin comillas); rediseño del diagrama de componentes y de secuencia.
- Documentación: `supuestos.md` (ventanas de promoción no solapadas, no «una sola activa»), ADR-0006 (la causa es *comprobar y luego actuar*, no una lectura sucia), ADR-0002 (justificación técnica de Java 25), sección de seguridad de `architecture.md` (matriz real de permisos).
- Versiones de `backend/pom.xml` y `frontend/package.json` alineadas con SemVer (antes `0.0.1-SNAPSHOT` y `0.0.0`).

### Añadido
- Documentación: `docs/guia-api.md`, `configuracion.md`, `pruebas.md`, `seguridad.md`, índice `docs/README.md`, glosario español/inglés, ciclo de vida de la orden, árbol de decisión del descuento, vista de CI/CD, sección de operación y guía para leer el código.
- README: ruta de lectura, tiempos medidos, solución de problemas, decisiones de un vistazo y mapa de la documentación.
- ADR-0013 (CI/CD y contenedores) y ADR-0014 (estrategia de pruebas).
- `DB_PORT` configurable para el puerto de PostgreSQL en el host; pgAdmin con versión fija (`9.20`).

## [1.0.0] — 2026-12-20
### Añadido
- **Frontend Angular 22** (zoneless, signals, Material) con cliente HTTP generado desde `docs/openapi.yaml`: autenticación, productos, inventario, órdenes (cotizador, pedido aleatorio, clave de idempotencia), reportes, usuarios, auditoría y promociones. 126 pruebas unitarias y 5 e2e con Playwright.
- Contrato OpenAPI preciso: paginación (`page`, `size`, `sort`), respuestas 201/200 y 204, y esquema de error `Problem` en todas las operaciones.
- Documentación inicial: arquitectura (C4 + modelo de datos), 12 ADRs, supuestos, guía de demostración, README, CONTRIBUTING.

## [0.9.0] — 2026-12-20
### Añadido
- Perfil `demo` con usuarios, 15 productos, historial de órdenes y una promoción vigente (`DemoDataIT` valida las cifras).
- Imagen Docker del API (multi-etapa, sin root, healthcheck sin `curl`) y `docker-compose.yml` (BD, API, web y pgAdmin opcional).
- GitHub Actions: CI, release a GHCR, CodeQL; Dependabot y plantilla de PR.

## [0.4.0] — 2026-12-20
### Añadido
- Gestión de usuarios por administrador (con protección contra auto-bloqueo) y cambio de contraseña.
- Reportes: productos activos, top 5 más vendidos, top 5 clientes, con desempates deterministas.
- Pruebas de arquitectura (ArchUnit), contrato OpenAPI versionado y umbrales de calidad en `verify`: JaCoCo, Checkstyle, SpotBugs.

## [0.3.0] — 2026-12-20
### Añadido
- **Promociones y descuentos:** ventana parametrizable; 10 %, 50 % en pedido aleatorio (reemplaza al 10 %) y +5 puntos de cliente frecuente; política de apilamiento intercambiable.
- **Órdenes:** creación idempotente (`Idempotency-Key`), pedido aleatorio, cotizador, cancelación con reposición de stock; precios congelados en la orden.
- Pruebas de concurrencia con hilos reales: sobreventa, interbloqueos, claves duplicadas en carrera y cancelaciones simultáneas.

## [0.2.0] — 2026-12-20
### Añadido
- **Auditoría** inmutable, escrita en la misma transacción que cada operación.
- **Catálogo:** productos y categorías, búsqueda multicriterio, bloqueo optimista, baja lógica.
- **Inventario:** actualización atómica de stock, kardex y ajustes.

## [0.1.0] — 2026-12-20
### Añadido
- Esqueleto Spring Boot 4.1 / Java 25 con Flyway y Testcontainers; esquema V1 con restricciones de integridad.
- Autenticación JWT (registro, login), BCrypt y errores `ProblemDetail`.

[Sin publicar]: https://github.com/ronaltrianat/ecommerce-challenge/compare/v1.0.3...HEAD
[1.0.3]: https://github.com/ronaltrianat/ecommerce-challenge/compare/v1.0.2...v1.0.3
[1.0.2]: https://github.com/ronaltrianat/ecommerce-challenge/compare/v1.0.1...v1.0.2
[1.0.1]: https://github.com/ronaltrianat/ecommerce-challenge/compare/v1.0.0...v1.0.1
[1.0.0]: https://github.com/ronaltrianat/ecommerce-challenge/compare/v0.9.0...v1.0.0
[0.9.0]: https://github.com/ronaltrianat/ecommerce-challenge/compare/v0.4.0...v0.9.0
[0.4.0]: https://github.com/ronaltrianat/ecommerce-challenge/compare/v0.3.0...v0.4.0
[0.3.0]: https://github.com/ronaltrianat/ecommerce-challenge/compare/v0.2.0...v0.3.0
[0.2.0]: https://github.com/ronaltrianat/ecommerce-challenge/compare/v0.1.0...v0.2.0
[0.1.0]: https://github.com/ronaltrianat/ecommerce-challenge/releases/tag/v0.1.0
