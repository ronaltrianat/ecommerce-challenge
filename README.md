# E-commerce — prueba técnica PRT-232

Servicio e-commerce (productos, inventario, órdenes, descuentos por promoción, reportes y auditoría) con **Spring Boot 4.1 / Java 25** y un frontend **Angular 22**, sobre **PostgreSQL 17**. Monolito modular con las decisiones documentadas y verificadas por pruebas automáticas.

> **Video de demostración (≈ 11 min):** [https://youtu.be/4jq3Kp-SFyM](https://youtu.be/4jq3Kp-SFyM) · **Repetir la demo:** [`docs/demo.md`](docs/demo.md)
>
> **Idioma:** la documentación está en español; el código, los identificadores y los nombres de pruebas, en inglés. Glosario en [`docs/supuestos.md`](docs/supuestos.md#glosario-españolinglés).

## Ruta de lectura sugerida

1. **Arráncalo** (sección siguiente, un comando) e inicia sesión como `ana@demo.local`.
2. **Pruébalo (5 min):** *Productos* → *Agregar* → *Ver mi pedido* (el cotizador muestra el descuento antes de confirmar) → *Pedido aleatorio*. Con `admin@demo.local`: *Reportes*, *Auditoría*, *Promociones*.
3. **Entiéndelo:** [decisiones de un vistazo](#decisiones-de-un-vistazo) → [`docs/architecture.md`](docs/architecture.md) → [ADR-0005](docs/adr/0005-politica-de-descuentos.md) (descuentos) y [ADR-0006](docs/adr/0006-concurrencia-de-stock.md) (stock).
4. **Compruébalo:** [`docs/pruebas.md`](docs/pruebas.md) mapea cada regla de negocio a la prueba que la verifica.

## Arranque (un comando)

Requisitos: **Docker con Compose v2** y los puertos libres `4200` (web), `8080` (API) y `5432` (BD, solo `127.0.0.1`); si alguno está ocupado, cámbialo en `.env` (ver [solución de problemas](#solución-de-problemas)).

```bash
cp .env.example .env          # en PowerShell: copy .env.example .env
docker compose up --build
```

La primera vez compila ambas imágenes: **≈ 6 minutos** medidos en frío (descarga de dependencias de Maven y npm); las siguientes, segundos. Cuando los tres contenedores están `healthy`:

| Qué | Dónde |
|---|---|
| Aplicación web | http://localhost:4200 |
| API + Swagger UI | http://localhost:8080/swagger-ui.html |
| Salud | http://localhost:8080/actuator/health |

El `.env.example` activa el perfil `demo`: usuarios, 15 productos, historial de órdenes y una promoción vigente. **Contraseña de todas las cuentas: `Demo-Password-1`.**

| Usuario | Para qué |
|---|---|
| `admin@demo.local` | Administrador: gestiona todo |
| `ana@demo.local` | Cliente **frecuente** (descuento 15 % / 55 %) |
| `luis@demo.local` | Cliente nuevo (descuento 10 % / 50 %) |

Detalle de los datos y casos de demostración: [`docs/demo.md`](docs/demo.md). Sin perfil `demo` la BD queda vacía y el primer administrador se crea con `ADMIN_EMAIL` / `ADMIN_PASSWORD`. **No uses el perfil demo fuera de una demostración.** Todas las variables: [`docs/configuracion.md`](docs/configuracion.md).

## Qué hace

* **Catálogo e inventario:** CRUD de productos con búsqueda multicriterio, stock por producto, ajustes y kardex.
* **Órdenes:** creación **idempotente**, cotizador, cancelación con reposición de stock y **pedido aleatorio** (el servidor elige los productos).
* **Descuentos** (solo si la orden se registra dentro del rango de fechas de la promoción, parametrizable):

  | Caso | Descuento |
  |---|---|
  | Orden normal | 10 % |
  | Pedido aleatorio | **50 %** (reemplaza al 10 %, no se acumula) |
  | Cliente frecuente (≥ 3 órdenes en 90 días) | **+5 puntos** sobre cualquiera de los dos: 15 % o 55 % |
  | Fuera del rango | 0 % |

* **Reportes** (productos activos, top 5 más vendidos, top 5 clientes), **auditoría** append-only, **usuarios y roles** (ADMIN / CUSTOMER) con JWT.

## Requisito → dónde está

| Requisito PRT-232 | Implementación | Pruebas |
|---|---|---|
| API Spring Boot + frontend TypeScript | `backend/`, `frontend/` | — |
| Productos, inventario, órdenes (CRUD) | módulos `catalog`, `inventory`, `orders`. En órdenes, «borrar» = **cancelar** (estado `CANCELLED`, sin `DELETE`) para conservar el historial; en productos, baja lógica | `CatalogApiIT`, `InventoryApiIT`, `OrderFlowIT` |
| Login, creación y gestión de usuarios | módulo `users` (JWT, roles) | `AuthApiIT`, `UserAdminApiIT` |
| Reporte: productos activos | `GET /api/v1/reports/active-products` | `ReportApiIT` |
| Reporte: top 5 más vendidos | `GET /api/v1/reports/top-products` | `ReportApiIT` |
| Reporte: top 5 clientes frecuentes | `GET /api/v1/reports/top-customers` | `ReportApiIT` |
| Búsqueda multicriterio de productos | `GET /api/v1/products?q&categoryId&minPrice…` | `CatalogApiIT` |
| Auditoría | módulo `audit`, `GET /api/v1/audit-logs` | `AuditApiIT` |
| Descuento 10 % en rango parametrizado | `promotions` + pantalla *Promociones* | `DiscountEngineTest`, `PromotionApiIT` |
| 50 % pedido aleatorio dentro del rango | `POST /api/v1/orders/random` | `DiscountEngineTest`, `OrderFlowIT` |
| +5 % cliente frecuente | `FrequentCustomerRule` | `DiscountEngineTest`, `OrderFlowIT` |
| **Obligatorio** — versionamiento | Git, Conventional Commits, SemVer + tags — [ADR-0010](docs/adr/0010-monorepo-y-versionado.md), [`CHANGELOG.md`](CHANGELOG.md), [releases](../../releases) | — |
| **Obligatorio** — pruebas unitarias | 51 unitarias + 89 de integración en backend, 128 unitarias y 6 e2e en frontend — [`docs/pruebas.md`](docs/pruebas.md) | `./mvnw verify`, `npm test` |
| Plus — CI/CD | [`.github/workflows`](.github/workflows) (CI, release, CodeQL) — vista en [`docs/architecture.md`](docs/architecture.md#10-cicd) | — |
| Plus — contenerización | `backend/Dockerfile`, `frontend/Dockerfile`, `docker-compose.yml`; imágenes publicadas por el workflow de release en `ghcr.io/ronaltrianat/ecommerce-challenge-backend` y `-frontend` | healthchecks, Trivy |
| Plus — análisis estático | Checkstyle y SpotBugs dentro de `verify`; JaCoCo con umbrales; ESLint, CodeQL, Trivy, gitleaks — umbrales en [`docs/pruebas.md`](docs/pruebas.md#umbrales-de-calidad-que-rompen-el-build) | — |
| Plus — documentación Markdown | este archivo y [`docs/`](docs/README.md) | — |
| Entregable — código + base de datos | **Las migraciones Flyway son la BD entregable** (`backend/src/main/resources/db/migration`; los datos demo, en `db/demo`). Referencia legible: [`docs/db/schema.sql`](docs/db/schema.sql) y el ERD de [`docs/architecture.md`](docs/architecture.md#6-modelo-de-datos) | `SchemaConstraintsIT` |

## Decisiones de un vistazo

| Tema | Decisión | Por qué | ADR |
|---|---|---|---|
| Estructura | Monolito modular con límites verificados por ArchUnit | Una sola transacción para orden + stock + descuento; extraíble después | [0001](docs/adr/0001-monolito-modular.md) |
| Descuentos | 50 % reemplaza al 10 %; +5 puntos se suman; política intercambiable | El enunciado es ambiguo; cambiar la lectura es cambiar una clase | [0005](docs/adr/0005-politica-de-descuentos.md) |
| Stock | `UPDATE` condicional atómico + bloqueo ordenado + `CHECK ≥ 0` | Sin sobreventa ni interbloqueos con cualquier número de instancias | [0006](docs/adr/0006-concurrencia-de-stock.md) |
| Auditoría | Eventos escritos en la misma transacción; tabla append-only | Si la operación revierte, la bitácora también | [0004](docs/adr/0004-auditoria-por-eventos.md) |
| Autenticación | JWT sin estado + BCrypt | SPA y API replicable; limitación: no se revoca antes de expirar | [0003](docs/adr/0003-autenticacion-jwt.md) |
| Base de datos | PostgreSQL real también en pruebas (sin H2), Flyway | Las restricciones del esquema se prueban de verdad | [0007](docs/adr/0007-postgresql-flyway-testcontainers.md) |

Las 14 decisiones: [`docs/adr`](docs/adr/README.md).

## Mapa de la documentación

| Documento | Para qué |
|---|---|
| [`docs/architecture.md`](docs/architecture.md) | Diagramas C4, flujo de orden, estados, modelo de datos, operación, CI/CD, dónde empezar a leer el código |
| [`docs/guia-api.md`](docs/guia-api.md) | Recorrido con `curl`, errores y permisos por rol |
| [`docs/supuestos.md`](docs/supuestos.md) | Cómo se interpretó el enunciado, glosario y limitaciones |
| [`docs/configuracion.md`](docs/configuracion.md) | Todas las variables de entorno y propiedades |
| [`docs/pruebas.md`](docs/pruebas.md) | Cómo ejecutar cada prueba y qué regla verifica cada una |
| [`docs/seguridad.md`](docs/seguridad.md) | Qué protege, qué no y por qué |
| [`docs/demo.md`](docs/demo.md) | Datos demo y casos de descuento para repetir la demostración |
| [`docs/adr/`](docs/adr/README.md) | Decisiones de arquitectura |
| [`docs/openapi.yaml`](docs/openapi.yaml) | Contrato del API (verificado por una prueba) |
| [`CONTRIBUTING.md`](CONTRIBUTING.md) · [`CHANGELOG.md`](CHANGELOG.md) | Flujo de trabajo y versiones |

## Desarrollo y pruebas

```bash
# Backend (Java 25; Docker para Testcontainers)
cd backend
export JWT_SECRET=local-test-only-0123456789abcdef0123
./mvnw verify          # unitarias + integración + arquitectura + contrato + cobertura + Checkstyle + SpotBugs (≈ 1 min)

# Frontend (Node 24)
cd frontend
npm ci && npm run lint && npm test && npm run build
```

En Windows, ejecuta los comandos desde Git Bash o WSL (`./mvnw` y `export` son de bash); en PowerShell, `.\mvnw.cmd` y `$env:JWT_SECRET="..."`.

## Solución de problemas

| Síntoma | Causa y solución |
|---|---|
| `port is already allocated` al levantar | Otro proceso usa 4200, 8080 o 5432. Cambia `WEB_PORT`, `API_PORT` o `DB_PORT` en `.env` y repite `docker compose up`. |
| Reinicié el equipo / Docker y el API no responde | Con versiones anteriores del compose la BD no volvía a arrancar sola. Recupera todo **sin perder datos** con `docker compose up -d` (sin `-v`). Con el compose actual (`restart: unless-stopped` en `db`) se recupera sola; para aplicarlo en un stack ya creado, ejecuta `docker compose up -d` una vez. |
| Las órdenes salen con **0 % de descuento** | La promoción demo se crea relativa al día en que se creó la BD (hace 7 días → dentro de 30) y puede haber caducado en un volumen viejo. O bien edítala en *Promociones* (admin), o recrea los datos: `docker compose down -v && docker compose up --build`. |
| Cambié `SPRING_PROFILES_ACTIVE` y no pasa nada | La BD ya existe en el volumen. `docker compose down -v` la borra y se vuelve a inicializar. |
| El API no arranca: `JWT_SECRET` | Falta o tiene menos de 32 caracteres. Genera una: `openssl rand -base64 48`. |
| `POSTGRES_PASSWORD` / `JWT_SECRET` «copy .env.example to .env first» | No existe `.env`: `cp .env.example .env`. |
| El primer arranque tarda | Se compilan backend y frontend dentro de Docker (≈ 6 min en frío). Después, segundos. |
| La web carga pero todo da 401 | El token expiró (1 h). Vuelve a iniciar sesión. |
| Quiero ver los logs | `docker compose logs -f api` (cada línea lleva el `requestId` entre corchetes). |
| Quiero empezar de cero | `docker compose down -v` (borra los datos) y `docker compose up --build`. |

## Estructura

```
backend/    Spring Boot (módulos: users catalog inventory promotions orders reporting audit)
frontend/   Angular 22 (cliente API generado con orval)
docs/       architecture · guia-api · supuestos · configuracion · pruebas · seguridad · demo · adr/ · openapi.yaml · db/
.github/    CI, release a GHCR, CodeQL, Dependabot
docker-compose.yml  .env.example
```
