# E-commerce — prueba técnica PRT-232

Servicio e-commerce (productos, inventario, órdenes, descuentos por promoción, reportes y auditoría) con **Spring Boot 4.1 / Java 25** y un frontend **Angular 22**, sobre **PostgreSQL 17**. Monolito modular con decisiones documentadas.

> **Video de demostración:** _(pendiente de grabar y enlazar aquí)_ · **Guion:** [`docs/demo.md`](docs/demo.md)

## Arranque (un comando)

Requisitos: Docker con Compose v2.

```bash
cp .env.example .env
docker compose up --build
```

| Qué | Dónde |
|---|---|
| Aplicación web | http://localhost:4200 |
| API + Swagger UI | http://localhost:8080/swagger-ui.html |
| Salud | http://localhost:8080/actuator/health |

Con `SPRING_PROFILES_ACTIVE=demo` (valor por defecto de `.env.example`) se cargan datos de ejemplo. Todas las cuentas usan la contraseña `Demo-Password-1`:

| Usuario | Rol | Nota |
|---|---|---|
| `admin@demo.local` | ADMIN | gestiona todo |
| `ana@demo.local` | CUSTOMER | cliente **frecuente** |
| `luis@demo.local` | CUSTOMER | cliente nuevo |

Sin perfil `demo`, la BD queda vacía y el primer administrador se crea con `ADMIN_EMAIL` / `ADMIN_PASSWORD` del `.env`. **No uses el perfil demo fuera de una demostración.**

## Requisito → dónde está

| Requisito PRT-232 | Implementación | Pruebas |
|---|---|---|
| API Spring Boot + frontend TypeScript | `backend/`, `frontend/` | — |
| Productos, inventario, órdenes (CRUD) | módulos `catalog`, `inventory`, `orders` | `CatalogApiIT`, `InventoryApiIT`, `OrderFlowIT` |
| Login, creación y gestión de usuarios | módulo `users` (JWT, roles) | `AuthApiIT`, `UserAdminApiIT` |
| Reporte: productos activos | `GET /api/v1/reports/active-products` | `ReportApiIT` |
| Reporte: top 5 más vendidos | `GET /api/v1/reports/top-products` | `ReportApiIT` |
| Reporte: top 5 clientes frecuentes | `GET /api/v1/reports/top-customers` | `ReportApiIT` |
| Búsqueda multicriterio de productos | `GET /api/v1/products?q&categoryId&minPrice…` | `CatalogApiIT` |
| Auditoría | módulo `audit`, `GET /api/v1/audit-logs` | `AuditApiIT` |
| Descuento 10 % en rango parametrizado | `promotions` + pantalla Promociones | `DiscountEngineTest`, `PromotionApiIT` |
| 50 % pedido aleatorio dentro del rango | `POST /api/v1/orders/random` | `DiscountEngineTest`, `OrderFlowIT` |
| +5 % cliente frecuente | `FrequentCustomerRule` | `DiscountEngineTest`, `OrderFlowIT` |
| **Obligatorio** — versionamiento | Git, Conventional Commits, SemVer + tags — [ADR-0010](docs/adr/0010-monorepo-y-versionado.md), [`CHANGELOG.md`](CHANGELOG.md) | — |
| **Obligatorio** — pruebas unitarias | `backend/src/test`, `frontend/src` | ver abajo |
| Plus — CI/CD | [`.github/workflows`](.github/workflows) | — |
| Plus — contenerización | `backend/Dockerfile`, `frontend/Dockerfile`, `docker-compose.yml` | healthchecks |
| Plus — análisis estático | Checkstyle + SpotBugs en `verify`; ESLint, CodeQL, Trivy | — |
| Plus — documentación Markdown | este archivo, [`docs/`](docs) | — |
| Entregable — código + BD | migraciones Flyway, [`docs/db/schema.sql`](docs/db/schema.sql) | `SchemaConstraintsIT` |

## Decisiones que conviene leer

* **Descuentos** (el enunciado es ambiguo): el 50 % *reemplaza* al 10 %; el +5 % se *suma* → 10 / 50 / 15 / 55 %. [ADR-0005](docs/adr/0005-politica-de-descuentos.md)
* **Stock sin sobreventa** bajo concurrencia: `UPDATE` condicional atómico, probado con hilos reales. [ADR-0006](docs/adr/0006-concurrencia-de-stock.md)
* **Auditoría** atómica con cada operación. [ADR-0004](docs/adr/0004-auditoria-por-eventos.md)
* Todas: [`docs/adr`](docs/adr/README.md) · Arquitectura y diagramas: [`docs/architecture.md`](docs/architecture.md) · Supuestos y limitaciones: [`docs/supuestos.md`](docs/supuestos.md)

## Desarrollo y pruebas

```bash
# Backend (Java 25, Docker para Testcontainers)
cd backend
export JWT_SECRET=local-test-only-0123456789abcdef0123
./mvnw verify          # unitarias + integración + arquitectura + contrato + cobertura + Checkstyle + SpotBugs

# Frontend (Node 24)
cd frontend
npm ci && npm run lint && npm test && npm run build
```

Contrato de la API: [`docs/openapi.yaml`](docs/openapi.yaml). Guía de contribución: [`CONTRIBUTING.md`](CONTRIBUTING.md).

## Estructura

```
backend/    Spring Boot (módulos: users catalog inventory promotions orders reporting audit)
frontend/   Angular 22 (cliente API generado con orval)
docs/       architecture.md · adr/ · supuestos.md · demo.md · openapi.yaml · db/schema.sql
.github/    CI, release a GHCR, CodeQL, Dependabot
docker-compose.yml  .env.example
```
