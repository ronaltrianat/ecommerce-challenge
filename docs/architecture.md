# Arquitectura

Resumen de cómo está construido el sistema y por qué. Las decisiones puntuales están en [`docs/adr/`](adr/README.md); los supuestos de negocio, en [`supuestos.md`](supuestos.md).

## 1. Contexto (C4 nivel 1)

```mermaid
flowchart LR
    customer(["Cliente<br/>(CUSTOMER)"])
    admin(["Administrador<br/>(ADMIN)"])
    sys["Plataforma e-commerce<br/>productos · inventario · órdenes · descuentos"]
    customer -->|navega, compra, pedido aleatorio| sys
    admin -->|catálogo, stock, usuarios, promoción, reportes, auditoría| sys
```

No hay sistemas externos: no existe pasarela de pago, envío ni correo (fuera de alcance, ver `supuestos.md`).

## 2. Contenedores (C4 nivel 2)

```mermaid
flowchart LR
    browser(["Navegador"])
    subgraph compose["docker compose"]
        web["web<br/>nginx + Angular 22 (SPA)<br/>:4200"]
        api["api<br/>Spring Boot 4.1 · Java 25<br/>:8080"]
        db[("db<br/>PostgreSQL 17")]
    end
    browser -->|HTML/JS| web
    browser -->|"/api/* (mismo origen)"| web
    web -->|proxy /api| api
    api -->|JDBC + Flyway| db
    browser -.->|Swagger UI| api
```

* El navegador solo habla con `web`; nginx reenvía `/api/` a `api`. Mismo origen, así que no hace falta CORS en el despliegue, sea cual sea `WEB_PORT`: nginx conserva el `Host` con su puerto. Con `ng serve` tampoco: el servidor de desarrollo usa un proxy (`proxy.conf.json`). La configuración CORS (`CORS_ORIGINS`) existe por si otro cliente llama al API directamente desde un navegador.
* `api` es un único proceso sin estado: la autenticación es JWT, no hay sesión en memoria. Se puede replicar detrás de un balanceador sin cambios.
* La base de datos es el único componente con estado.

## 3. Componentes del backend (C4 nivel 3)

Monolito modular, empaquetado por funcionalidad. Cada módulo se divide en `api` (contrato público hacia otros módulos), `web` (controladores y DTOs), `application` (casos de uso, único lugar con `@Transactional`) y `domain` (entidades y reglas).

```mermaid
flowchart TB
    orders["<b>orders</b><br/>crear · aleatorio · cotizar · cancelar"]
    inventory["<b>inventory</b><br/>stock atómico · kardex"]
    promotions["<b>promotions</b><br/>promoción + motor de descuentos (puro)"]
    catalog["<b>catalog</b><br/>productos · búsqueda"]
    users["<b>users</b><br/>login · registro · gestión"]
    bus(["AuditEvent<br/>(evento de aplicación)"])
    audit["<b>audit</b><br/>bitácora append-only"]
    reporting["<b>reporting</b><br/>3 reportes (SQL)"]
    db[("PostgreSQL")]

    orders -->|"ProductLookup"| catalog
    orders -->|"StockReservation"| inventory
    orders -->|"PricingService"| promotions
    inventory -->|"escucha ProductCreated"| catalog

    users -.-> bus
    catalog -.-> bus
    inventory -.-> bus
    promotions -.-> bus
    orders -.-> bus
    bus -.->|"BEFORE_COMMIT"| audit

    reporting -.->|"lee tablas por SQL"| db
```

Flechas continuas = dependencia de compilación hacia el paquete `api` del otro módulo. Flechas punteadas = eventos o lectura directa. Todos los módulos que cambian datos publican un `AuditEvent`; `audit` lo escribe en la misma transacción. Los componentes transversales (`config`: seguridad, OpenAPI y reloj; `shared`: `ProblemDetail`, `RequestId`, paginación) los usan todos y no se dibujan para no ensuciar el diagrama. Las reglas se verifican automáticamente en `ArchitectureTest` (ArchUnit): sin ciclos entre módulos, acceso entre módulos solo vía `..api..`, `@Transactional` solo en `application`, `promotions.domain.pricing` sin Spring, JPA ni `Clock`.

## 4. Crear una orden (el flujo crítico)

```mermaid
sequenceDiagram
    autonumber
    actor C as Cliente
    participant OC as OrderController
    participant OP as OrderPlacementService
    participant PS as PricingService
    participant IS as InventoryService
    participant DB as PostgreSQL
    C->>OC: POST /orders (Idempotency-Key)
    OC->>OP: place(command)
    Note over OC,OP: ¿Idempotency-Key ya usada? Misma petición → se devuelve la orden original (200).<br/>Otra petición distinta con la misma clave → 422.
    OP->>PS: price(subtotal, tipo, cliente, now)
    PS-->>OP: descuentos (10 / 50 / +5) y total
    OP->>DB: INSERT orders, order_item, order_discount
    OP->>IS: reserve(líneas ordenadas por productId)
    IS->>DB: UPDATE inventory SET qty = qty - n WHERE product_id = ? AND qty >= n
    alt el UPDATE afecta 0 filas (sin stock)
        IS-->>OP: InsufficientStockException → rollback de todo (409)
    else hay stock
        IS->>DB: INSERT inventory_movement (kardex)
    end
    OP->>DB: AuditEvent (BEFORE_COMMIT, misma transacción)
    OP-->>C: 201 Created
```

Todo ocurre en **una transacción** `READ COMMITTED`: precio, filas de la orden, descuento de stock y auditoría se confirman juntos o no se confirma nada. La garantía anti-sobreventa la da la BD (UPDATE condicional atómico + `CHECK (quantity_on_hand >= 0)`), no el código Java. Detalle en [ADR-0006](adr/0006-concurrencia-de-stock.md).

## 5. Motor de descuentos

```mermaid
flowchart LR
    ctx["DiscountContext<br/>subtotal · tipo · ¿frecuente? · now · promoción"]
    r1["RangeBaseRule<br/>10 % en rango"]
    r2["RandomOrderRule<br/>50 % si es aleatoria"]
    r3["FrequentCustomerRule<br/>+5 %"]
    pol{{"StackingPolicy"}}
    out["PricingResult<br/>% efectivo · desglose · total"]
    ctx --> r1 & r2 & r3 --> pol --> out
```

Regla por defecto (`HighestBasePlusAdditivePolicy`): del grupo BASE gana el mayor porcentaje (el 50 % **reemplaza** al 10 %) y el grupo ADDITIVE se **suma** (+5 puntos). Resultados: 10 %, 50 %, 15 %, 55 %. `CascadingPolicy` es la alternativa si el negocio quisiera descuentos encadenados. El redondeo (`HALF_UP`, 2 decimales) se aplica una sola vez sobre el descuento total y la última línea del desglose absorbe el resto, de modo que la suma del desglose siempre coincide con el total.

## 6. Modelo de datos

```mermaid
erDiagram
    app_user ||--o{ orders : "realiza"
    orders ||--|{ order_item : "contiene"
    orders ||--o{ order_discount : "desglosa"
    promotion |o--o{ orders : "aplicada"
    category |o--o{ product : "clasifica"
    product ||--|| inventory : "stock"
    product ||--o{ inventory_movement : "kardex"
    product ||--o{ order_item : "snapshot"
    app_user |o--o{ audit_log : "actor"

    app_user { bigint id PK
        varchar email UK
        varchar role "ADMIN | CUSTOMER"
        varchar status "ACTIVE | DISABLED" }
    product { bigint id PK
        varchar sku UK
        numeric price
        boolean active
        bigint version "bloqueo optimista" }
    inventory { bigint product_id PK
        int quantity_on_hand "CHECK >= 0" }
    inventory_movement { bigint id PK
        int delta
        varchar reason "INITIAL ORDER CANCEL ADJUSTMENT"
        int resulting_qty }
    promotion { bigint id PK
        timestamptz starts_at
        timestamptz ends_at "EXCLUDE: sin solapes activos"
        numeric base_pct
        numeric random_pct
        numeric frequent_bonus_pct }
    orders { bigint id PK
        varchar status "PLACED | CANCELLED"
        varchar order_type "STANDARD | RANDOM"
        numeric subtotal
        numeric discount_total
        numeric total "CHECK = subtotal - descuento"
        uuid idempotency_key "UNIQUE con customer_id"
        varchar request_hash }
    order_item { bigint id PK
        varchar sku_snapshot
        numeric unit_price "precio congelado"
        int quantity }
    order_discount { bigint id PK
        varchar rule_code
        numeric percent
        numeric amount }
    audit_log { bigint id PK
        timestamptz occurred_at
        varchar action
        jsonb details "append-only (trigger)" }
```

El esquema completo, con índices, restricciones y triggers, está en [`db/schema.sql`](db/schema.sql) (volcado de lo que producen las migraciones Flyway). Principios: el dinero es `NUMERIC(12,2)`; las fechas son `timestamptz` en UTC; las reglas que no deben romperse nunca (stock ≥ 0, total coherente, una sola promoción activa por instante, bitácora append-only) viven **en la base de datos**, no solo en el código.

## 7. Seguridad

* JWT HS256 sin estado (`oauth2-resource-server`), contraseñas con BCrypt (`DelegatingPasswordEncoder`), roles `ADMIN` / `CUSTOMER`.
* **Autorización en dos capas:** `SecurityConfig` decide por ruta (salud, Swagger, login y registro son públicos; `/api/v1/users/**` es solo `ADMIN`; el resto exige autenticación; todo lo demás, `denyAll`) y cada controlador administrativo añade `@PreAuthorize("hasRole('ADMIN')")` (catálogo en escritura, promociones, inventario, reportes, auditoría). La matriz completa por rol está en [`guia-api.md`](guia-api.md#permisos-por-rol).
* Un cliente no puede ver órdenes ajenas: devuelve 404, no 403, para no revelar que existen.
* Errores 401/403 también salen como `ProblemDetail` (RFC 9457), con `code` y `requestId` para correlacionar con los logs.
* El API **no arranca** sin `JWT_SECRET` de al menos 32 caracteres. Ningún secreto está en el repositorio.
* Resumen de medidas y limitaciones: [`seguridad.md`](seguridad.md).

## 8. Pruebas y calidad

| Nivel | Qué cubre | Herramienta |
|---|---|---|
| Unitarias | Motor de descuentos (tabla de casos y bordes), planificador de pedido aleatorio, JWT | JUnit 5, AssertJ |
| Integración | Flujos HTTP completos contra PostgreSQL real, restricciones del esquema, auditoría, reportes, datos demo | Testcontainers (`*IT`, failsafe) |
| Concurrencia | Sobreventa, deadlocks, claves de idempotencia duplicadas, doble cancelación (hilos reales) | Testcontainers |
| Arquitectura | Límites entre módulos, capas, pureza del motor | ArchUnit |
| Contrato | `/v3/api-docs.yaml` igual a `docs/openapi.yaml` | Snapshot test |
| Estático | Estilo y errores comunes; bugs probables | Checkstyle, SpotBugs |
| Cobertura | ≥ 80 % líneas, ≥ 65 % ramas; ≥ 95 % / 90 % en el motor de descuentos | JaCoCo (falla el build) |

Todo está enlazado a `./mvnw verify`: un solo comando es la puerta de calidad, local y en CI.

## 9. Ciclo de vida de la orden y regla de descuento

Una orden solo tiene dos estados y una transición. Cancelar es el equivalente a borrar: no existe `DELETE`, para conservar el historial y los reportes.

```mermaid
stateDiagram-v2
    [*] --> PLACED: crear orden<br/>(descuenta stock, guarda precios y descuentos)
    PLACED --> CANCELLED: cancelar<br/>(repone el stock, una sola vez)
    CANCELLED --> [*]
    note right of CANCELLED
        Una orden cancelada deja de contar
        para los reportes y para "cliente frecuente"
    end note
```

Cómo se decide el descuento de una orden (todo se evalúa con la hora del servidor en el instante de registrarla):

```mermaid
flowchart TD
    start(["Orden registrada en el instante t"]) --> win{"¿Hay promoción activa con<br/>inicio ≤ t < fin?"}
    win -->|"no"| zero["0 % de descuento"]
    win -->|"sí"| kind{"¿Tipo de orden?"}
    kind -->|"estándar"| p10["base 10 %"]
    kind -->|"pedido aleatorio"| p50["base 50 %<br/>(reemplaza al 10 %)"]
    p10 --> freq{"¿El cliente tiene ≥ 3 órdenes<br/>no canceladas en 90 días?"}
    p50 --> freq
    freq -->|"sí"| bonus["+5 puntos: 15 % o 55 %"]
    freq -->|"no"| plain["10 % o 50 %"]
    bonus --> round["Redondeo HALF_UP a 2 decimales,<br/>una sola vez sobre el total del descuento"]
    plain --> round
```

Los porcentajes, la ventana y los umbrales (3 órdenes, 90 días) son parámetros de la promoción, no constantes del código.

## 10. CI/CD

```mermaid
flowchart LR
    push(["push a main / pull request"])
    subgraph ci["ci.yml"]
        direction TB
        be["backend<br/>mvnw verify"]
        fe["frontend<br/>lint · tests · build · api:check"]
        sec["secrets<br/>gitleaks"]
        pr["pr-title<br/>solo en PR"]
        e2e["e2e<br/>compose + Playwright"]
        dk["docker (×2)<br/>build + Trivy"]
        be --> e2e
        fe --> e2e
        be --> dk
        fe --> dk
    end
    cq["codeql.yml<br/>Java y TypeScript<br/>(también semanal)"]
    tag(["tag vX.Y.Z"]) --> rel["release.yml<br/>imágenes a GHCR + GitHub Release"]
    dep["Dependabot<br/>PRs semanales"]
    push --> ci
    push --> cq
```

| Job | Qué garantiza |
|---|---|
| `backend` | `./mvnw verify`: pruebas, ArchUnit, contrato OpenAPI, JaCoCo, Checkstyle y SpotBugs |
| `frontend` | ESLint, Prettier, pruebas, build de producción y que el cliente generado coincida con `openapi.yaml` |
| `e2e` | levanta todo con `docker compose` y ejecuta Playwright |
| `docker` | construye cada imagen y falla con vulnerabilidades HIGH/CRITICAL que tengan corrección |
| `secrets` / `pr-title` | sin secretos en el historial; título de PR con Conventional Commits |
| `release` | al empujar un tag SemVer, publica `ghcr.io/ronaltrianat/ecommerce-challenge-backend` y `-frontend` (etiquetas `X.Y.Z`, `X.Y` y `latest`) y crea el Release |

## 11. Operación

| Tema | Cómo |
|---|---|
| **Salud** | `GET /actuator/health` (también `/health/liveness` y `/health/readiness`). El healthcheck de Docker del API usa la de *readiness*. |
| **Logs** | `docker compose logs -f api`. Cada línea de log emitida durante una petición lleva el `requestId` entre corchetes. |
| **Correlación** | Cada respuesta incluye `X-Request-Id` (se acepta el del cliente si es `[A-Za-z0-9._-]{1,64}`; si no, se genera). El mismo id sale en el cuerpo de los errores y en `audit_log.request_id`, así que un error que ve el usuario se rastrea hasta la auditoría. |
| **Respaldo** | `docker compose exec -T db pg_dump -U ecommerce ecommerce > backup.sql` (ajusta usuario y base si cambiaste `POSTGRES_*`). |
| **Restauración** | `docker compose exec -T db psql -U ecommerce ecommerce < backup.sql` sobre una BD vacía (`docker compose down -v` antes). |
| **Datos** | Volumen `ecommerce_pgdata`; `docker compose down` lo conserva, `down -v` lo borra. |
| **Migraciones** | Flyway las aplica al arrancar el API; si fallan, el API no arranca. Nunca se edita una migración ya aplicada. |
| **Base de datos desde el host** | `psql -h 127.0.0.1 -p ${DB_PORT:-5432} -U ecommerce ecommerce`; o pgAdmin: `docker compose --profile tools up` (http://localhost:5050, usuario `admin@example.com`, contraseña = `POSTGRES_PASSWORD`). |

## 12. Dónde empezar a leer el código

| Quiero entender… | Empieza en |
|---|---|
| Cómo se crea una orden de punta a punta | `orders/application/OrderPlacementService` |
| Cómo se calcula un descuento | `promotions/domain/pricing/DiscountEngine` y sus reglas (`RangeBaseRule`, `RandomOrderRule`, `FrequentCustomerRule`) + `StackingPolicy` |
| Cómo se evita la sobreventa | `inventory/application/InventoryService#reserve` |
| Cómo se arma el pedido aleatorio | `orders/application/RandomBasketPlanner` |
| Cómo se audita | `shared/AuditEvent`, `audit/application/AuditEventListener` y `AuditWriter` |
| Cómo se autentica | `config/SecurityConfig`, `users/application/JwtService` |
| Cómo salen los errores | `shared/GlobalExceptionHandler` |
| El esquema y sus restricciones | `backend/src/main/resources/db/migration/V1__schema.sql` |
| Qué rompe el build si alguien viola la arquitectura | `src/test/.../architecture/ArchitectureTest` |
| El frontend | `frontend/src/app/features/*` (una carpeta por pantalla) y `core/` (auth, interceptores, layout); el cliente HTTP está generado en `api/generated/` |
