# Supuestos, decisiones de interpretación y limitaciones

El enunciado (PRT-232) deja varios puntos abiertos. Esta es la lectura adoptada; cada una se puede cambiar sin tocar el resto (se indica dónde).

## Interpretación del enunciado

| Punto del enunciado | Lectura adoptada | Dónde cambiarla |
|---|---|---|
| «10 % en un rango de fechas parametrizado» | Una promoción editable por un administrador (pantalla **Promociones** o `PUT /api/v1/promotions/{id}`) con inicio, fin y porcentajes. Ventana `[inicio, fin)` en UTC. Solo una activa a la vez. | `promotions` (ADR-0005) |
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
* Redondeo a 2 decimales `HALF_UP`, una sola vez por orden.

## Limitaciones conocidas

* **Un usuario deshabilitado conserva su JWT hasta que expira (1 h).** No hay lista de revocación (ADR-0003).
* El token vive en `sessionStorage`: legible por JavaScript si hubiera un XSS (ADR-0003).
* **Swagger UI y `/v3/api-docs` están públicos.** Útil para revisar la prueba; en un despliegue real se desactivarían con `springdoc.api-docs.enabled=false`.
* Sin limitación de tasa en login: la fuerza bruta se registra en auditoría pero no se bloquea.
* El cotizador (`/orders/quote`) solo calcula carritos estándar; el descuento del pedido aleatorio se conoce al crearlo, porque el servidor elige los productos.
* Reportes y lecturas de inventario unen tablas con SQL (excepción acotada de ADR-0001).
* La promoción activa se evalúa con la hora del servidor; si su reloj se desfasa, la ventana también.
* Los datos demo (`SPRING_PROFILES_ACTIVE=demo`) crean cuentas con contraseña conocida. **Nunca** usar el perfil `demo` fuera de una demostración.
