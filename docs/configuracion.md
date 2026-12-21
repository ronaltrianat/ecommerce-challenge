# Referencia de configuración

Dos niveles: el archivo **`.env`** (lo lee `docker compose`) y las **propiedades de Spring** del API (`backend/src/main/resources/application*.properties`), que `docker-compose.yml` rellena a partir del `.env`. La plantilla comentada es [`.env.example`](../.env.example); `.env` está en `.gitignore`.

## Variables del `.env` (docker compose)

| Variable | ¿Obligatoria? | Valor en `.env.example` | Efecto |
|---|---|---|---|
| `POSTGRES_PASSWORD` | **Sí** (compose falla sin ella) | `change-me-demo-only` | Contraseña de PostgreSQL; el API la usa como `DB_PASSWORD`. |
| `POSTGRES_DB` | No | `ecommerce` | Nombre de la base de datos. |
| `POSTGRES_USER` | No | `ecommerce` | Usuario de la base de datos. |
| `JWT_SECRET` | **Sí** (el API no arranca sin ella) | valor de ejemplo | Clave HMAC de los JWT. **Mínimo 32 caracteres.** Generar una: `openssl rand -base64 48`. |
| `SPRING_PROFILES_ACTIVE` | No | `demo` | `demo` carga datos de ejemplo (ver [`demo.md`](demo.md)). Vacío = base de datos limpia. **Nunca `demo` fuera de una demostración.** |
| `ADMIN_EMAIL` | No | `admin@example.com` | Correo del primer administrador (solo sin perfil demo). |
| `ADMIN_PASSWORD` | No | vacía | Si se define y la tabla de usuarios está vacía, se crea el primer ADMIN. Vacía = no se crea. |
| `CORS_ORIGINS` | No | `http://localhost:4200` | Orígenes permitidos (lista separada por comas). Solo importa si el navegador llama al API directamente; con compose, nginx hace de proxy y no hay CORS. Excepción: detrás de un proxy con HTTPS, añade aquí el origen público (`https://…`), porque el API recibe la petición por HTTP. |
| `WEB_PORT` | No | `4200` | Puerto del host para la aplicación web. |
| `API_PORT` | No | `8080` | Puerto del host para el API y Swagger. |
| `DB_PORT` | No | `5432` | Puerto del host (solo `127.0.0.1`) para PostgreSQL. Cámbialo si ya tienes uno local. |

## Propiedades del API

| Propiedad | Entorno | Por defecto | Notas |
|---|---|---|---|
| `spring.datasource.url` | `DB_URL` | `jdbc:postgresql://localhost:5432/ecommerce` | Compose lo apunta a `db:5432`. |
| `spring.datasource.username` / `password` | `DB_USER` / `DB_PASSWORD` | `ecommerce` / `ecommerce` | Los valores por defecto solo sirven en desarrollo local. |
| `app.jwt.secret` | `JWT_SECRET` | **ninguno** | Obligatoria, ≥ 32 caracteres. |
| `app.jwt.ttl` | — | `PT1H` | Vida del token (ISO-8601). No hay refresh ni revocación. |
| `app.cors.allowed-origins` | `CORS_ORIGINS` | `http://localhost:4200` | |
| `app.bootstrap.admin-email` / `admin-password` | `ADMIN_EMAIL` / `ADMIN_PASSWORD` | `admin@example.com` / vacía | |
| `spring.jpa.hibernate.ddl-auto` | — | `validate` | Flyway es dueño del esquema; Hibernate solo valida. |
| `spring.data.web.pageable.max-page-size` | — | `100` | Tamaño máximo de página. |
| `management.endpoints.web.exposure.include` | — | `health,info` | Probes de salud activadas. |
| `springdoc.*` | — | activo | Swagger UI y `/v3/api-docs` están **públicos**; ver [`seguridad.md`](seguridad.md). |

Parámetros de **negocio** (no son configuración de despliegue): el porcentaje, la ventana de la promoción y los umbrales de cliente frecuente se editan desde la pantalla *Promociones* o `PUT /api/v1/promotions/{id}`.

## Perfiles

| Perfil | Qué hace |
|---|---|
| *(ninguno)* | Esquema Flyway vacío; primer admin por `ADMIN_*`. |
| `demo` | Añade la ubicación Flyway `db/demo` (`V1000__demo_data.sql`): 5 usuarios, 15 productos, historial y una promoción vigente. |

## Dónde se persisten los datos

El volumen de Docker `ecommerce_pgdata`. `docker compose down` lo conserva; **`docker compose down -v` lo borra** (necesario para cambiar entre perfil demo y limpio, o para recrear la promoción demo).
