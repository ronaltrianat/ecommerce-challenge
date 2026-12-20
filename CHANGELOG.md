# Changelog

Formato [Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/); versionado [SemVer](https://semver.org/lang/es/).

## [Sin publicar]

## [1.0.0] — 2026-12-20
### Añadido
- **Auth y usuarios**: registro, login JWT, gestión por administrador, cambio de contraseña.
- **Catálogo**: productos y categorías, búsqueda multicriterio, bloqueo optimista, baja lógica.
- **Inventario**: stock con actualización atómica, kardex de movimientos, ajustes.
- **Promociones y descuentos**: ventana parametrizable; 10 % / 50 % pedido aleatorio / +5 % cliente frecuente; política de apilamiento intercambiable.
- **Órdenes**: creación idempotente, pedido aleatorio, cotización, cancelación con reposición de stock.
- **Reportes**: productos activos, top 5 más vendidos, top 5 clientes.
- **Auditoría**: bitácora inmutable atómica con la operación.
- **Frontend Angular 22** con cliente generado desde el contrato OpenAPI.
- **Infraestructura**: Docker multi-etapa, `docker compose`, GitHub Actions (CI, release a GHCR, CodeQL), Dependabot.
- **Calidad**: pruebas unitarias, de integración (Testcontainers), de concurrencia y de arquitectura; JaCoCo con umbrales; Checkstyle; SpotBugs; contrato OpenAPI versionado.
- **Documentación**: arquitectura (C4 + ERD), 12 ADRs, supuestos, guía de demostración.
