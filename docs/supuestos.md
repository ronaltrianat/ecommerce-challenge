# Supuestos, decisiones de interpretación y limitaciones

El enunciado (PRT-232) deja varios puntos abiertos. Esta es la lectura adoptada; cada una se puede cambiar sin tocar el resto (se indica dónde).

## Interpretación del enunciado

| Punto del enunciado | Lectura adoptada | Dónde cambiarla |
|---|---|---|
| «10 % en un rango de fechas parametrizado» | Una promoción editable por un administrador (pantalla **Promociones** o `PUT /api/v1/promotions/{id}`) con inicio, fin y porcentajes. Ventana `[inicio, fin)` en UTC. No puede haber **ventanas solapadas** entre promociones activas (lo impide la BD), aunque sí varias con ventanas distintas. | `promotions` (ADR-0005) |
| «50 % para un pedido aleatorio, solo si se registra en el rango» | El **servidor** elige 1–5 productos activos con stock y 1–3 unidades de cada uno (`POST /orders/random`). El 50 % **reemplaza** al 10 %, no se acumula. Fuera del rango: se permite, sin descuento. | `RandomOrderRule`, `StackingPolicy` |
| «+5 % cliente frecuente» | Se **suma** en puntos porcentuales: 10 → 15 %, 50 → 55 %. Frecuente = ≥ 3 órdenes no canceladas en los últimos 90 días, sin contar la actual. Los tres números son parámetros de la promoción. Solo aplica dentro de la ventana. | `FrequentCustomerRule`, columnas de `promotion` |
| «Productos más vendidos» | Unidades vendidas en órdenes no canceladas. Empate: ingresos, luego id. | `ReportService` (ADR-0009) |
| «Clientes frecuentes» (top 5) | Número de órdenes no canceladas. Empate: gasto, luego id. | `ReportService` |
| «Productos activos» | Reporte de productos con `active = true` y su stock. Borrar un producto es **baja lógica**: el historial de órdenes lo sigue necesitando. | `catalog` |
| «Auditoría» | Quién, qué, cuándo, antes/después (jsonb), `requestId`. Cubre CRUD de productos, usuarios, promociones, ajustes de stock, órdenes, cambios de contraseña y login correcto/fallido. | `audit` (ADR-0004) |
| «Gestión de usuarios» | Registro público crea solo `CUSTOMER`. Un `ADMIN` lista, crea, edita rol/nombre y habilita/deshabilita. Un admin no puede deshabilitarse ni quitarse el rol a sí mismo. | `users` |
| «Búsqueda multicriterio» | Texto (nombre o SKU), categoría, rango de precio, activo, fechas de alta; orden y paginación. Los clientes solo ven productos activos. | `catalog` |
| «Inventario» | Un stock por producto, ajustes (+/−) con motivo y kardex de movimientos. Sin almacenes ni lotes. | `inventory` |

## Alcance fuera del enunciado (no implementado, a propósito)

Pasarela de pago, carrito persistente, envíos, correo, multimoneda, impuestos, recuperación de contraseña, refresh tokens, limitación de tasa, i18n del backend (los mensajes de error del API están en inglés; la UI muestra textos en español). Son ampliaciones, no omisiones: el enunciado no las pide.

## Reglas de negocio derivadas

* Estados de orden: `PLACED` y `CANCELLED`. Cancelar repone el stock (movimiento `CANCEL`) y la orden deja de contar para reportes y para «cliente frecuente».
* El precio se **congela** en la orden (`order_item.unit_price`, nombre y SKU): cambiar el precio después no altera el historial.
* Crear una orden exige `Idempotency-Key`. Reintentar la misma petición no duplica la orden.
* Un cliente solo ve y cancela sus propias órdenes; un ajeno devuelve 404 (no revela que existe).
* **Borrar una orden = cancelarla.** No hay `DELETE`: el historial alimenta reportes y la regla de cliente frecuente.
* Los clientes solo ven productos activos; uno inactivo les responde 404.
* Redondeo a 2 decimales `HALF_UP`, una sola vez por orden.

## Glosario español/inglés

El enunciado y la documentación usan español; el código, inglés. Equivalencias:

| En la documentación | En el código | Significado |
|---|---|---|
| orden (también «pedido») | `Order`, tabla `orders` | Compra registrada. «Orden» y «pedido» son sinónimos; el enunciado dice «órdenes». |
| pedido aleatorio | `OrderType.RANDOM`, `RandomOrderRule`, `ruleCode RANDOM_ORDER`, `POST /orders/random` | Orden cuyos productos elige el servidor |
| cliente frecuente | `frequent_customer`, `FrequentCustomerRule`, `ruleCode FREQUENT_CUSTOMER` | ≥ 3 órdenes no canceladas en 90 días |
| promoción / ventana / rango de fechas | `Promotion`, `starts_at`, `ends_at` | Periodo `[inicio, fin)` en que valen los descuentos |
| descuento base | `RANGE_BASE`, grupo `BASE` | El 10 % (o el 50 % si es aleatorio) |
| bono de cliente frecuente | grupo `ADDITIVE` | Los +5 puntos que se suman |
| kardex | tabla `inventory_movement` | Historial de movimientos de stock |
| baja lógica | `active = false` | Producto que deja de venderse sin borrarse |
| cancelar | `OrderStatus.CANCELLED` | Equivale a «borrar» una orden |
| idempotencia | cabecera `Idempotency-Key` | Reintentar una petición no la duplica |
| bitácora / auditoría | tabla `audit_log` | Registro append-only de quién hizo qué |

## Limitaciones conocidas

Versión ampliada, con qué se haría en producción: [`seguridad.md`](seguridad.md).

* **Un usuario deshabilitado conserva su JWT hasta que expira (1 h).** No hay lista de revocación (ADR-0003).
* El token vive en `sessionStorage`: legible por JavaScript si hubiera un XSS (ADR-0003).
* **Swagger UI y `/v3/api-docs` están públicos.** Útil para revisar la prueba; en un despliegue real se desactivarían con `springdoc.api-docs.enabled=false`.
* Sin limitación de tasa en login: la fuerza bruta se registra en auditoría pero no se bloquea.
* El cotizador (`/orders/quote`) solo calcula carritos estándar; el descuento del pedido aleatorio se conoce al crearlo, porque el servidor elige los productos.
* Reportes y lecturas de inventario unen tablas con SQL (excepción acotada de ADR-0001).
* La promoción activa se evalúa con la hora del servidor; si su reloj se desfasa, la ventana también.
* Los datos demo (`SPRING_PROFILES_ACTIVE=demo`) crean cuentas con contraseña conocida. **Nunca** usar el perfil `demo` fuera de una demostración.
