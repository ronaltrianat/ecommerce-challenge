# Guía de demostración y guion del video

Datos de demostración (perfil `demo`, activo por defecto en `.env.example`). Esta es la **fuente única** de las cuentas demo (el README solo resume tres). Todas usan la contraseña **`Demo-Password-1`**.

| Usuario | Rol | Situación |
|---|---|---|
| `admin@demo.local` | ADMIN | Ve y gestiona todo |
| `ana@demo.local` | CUSTOMER | **Cliente frecuente**: 6 órdenes en los últimos 70 días |
| `luis@demo.local` | CUSTOMER | Cliente nuevo (1 orden), **no** frecuente |
| `maria@demo.local`, `pedro@demo.local` | CUSTOMER | Historial para los reportes |

Catálogo: 15 productos (1 inactivo `OLD-001`, 2 con stock 2: `COF-001` y `DSK-001`). Hay una promoción **vigente hoy** (hace 7 días → dentro de 30): 10 % / 50 % aleatorio / +5 % frecuente. Los rankings no tienen empates: más vendidos `MOU-001` 11, `HDP-001` 7, `KEY-001` 6, `NTB-001` 5, `BTL-001` 4.

## Casos de descuento para mostrar (subtotal de ejemplo: ratón `MOU-001` = 24.50)

| # | Quién | Qué hace | Descuento esperado |
|---|---|---|---|
| 1 | Admin | En *Promociones*, mover la ventana al pasado → luis hace una orden | **0 %** (fuera de rango) |
| 2 | Admin | Restaurar la ventana → luis hace la misma orden | **10 %** → 2.45 |
| 3 | luis | **Pedido aleatorio** | **50 %** (reemplaza al 10 %) |
| 4 | ana | Orden normal | **15 %** (10 + 5 frecuente) → 3.68 |
| 5 | ana | **Pedido aleatorio** | **55 %** (50 + 5) |
| 6 | Admin | Ventana en el pasado → ana pide aleatorio | **0 %** (el 50 % solo vale dentro del rango) |
| 7 | luis | Pedir 3 de `COF-001` (stock 2) | **Error 409** «stock insuficiente», sin orden ni descuento de stock |

El cotizador de la pantalla de orden muestra el desglose **antes** de confirmar.

## Guion (8–10 min)

| Tiempo | Escena | Qué mostrar y decir |
|---|---|---|
| 0:00 | Introducción | El repositorio, los tags y `docs/adr`. «Monolito modular, decisiones documentadas». |
| 0:45 | Arranque limpio | `cp .env.example .env && docker compose up --build`; los tres contenedores *healthy*; Swagger en `:8080`. |
| 1:30 | Autenticación y roles | Login admin vs. cliente; el cliente no ve Usuarios ni Reportes. |
| 2:15 | Catálogo e inventario | Búsqueda combinada (texto + categoría + precio); crear producto; ajustar stock; kardex. |
| 3:30 | **Órdenes y descuentos** | Los 7 casos de la tabla anterior. Insistir en que el cálculo lo hace el servidor. |
| 6:00 | Reportes | Productos activos, top 5 vendidos, top 5 clientes. |
| 7:00 | Auditoría | Filtrar por entidad; abrir un registro con antes/después; mostrar el login fallido. |
| 7:40 | Calidad | `./mvnw verify` (resumen), cobertura JaCoCo, ArchUnit, CI en GitHub, imágenes en GHCR. |
| 9:00 | Cierre | Qué se decidió (ADR-0005, 0006), limitaciones (`supuestos.md`) y qué sigue. |

**Importante — la promoción demo caduca.** Se crea relativa al día en que se creó la base de datos (hace 7 días → dentro de 30). Antes de grabar o de repetir la demo en un volumen viejo, recrea los datos (`docker compose down -v && docker compose up --build`) o ajusta la ventana en la pantalla *Promociones*. Las órdenes que crees durante la demo cambian los rankings de los reportes: para repetir con los mismos números, recrea los datos.

Antes de grabar: probar el guion completo una vez, cerrar notificaciones, resolución 1080p, y verificar el enlace en una ventana de incógnito.
