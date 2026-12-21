# Guía de uso del API

Recorrido con `curl` del flujo completo. Todos los comandos se ejecutaron contra el stack de `docker compose` con el perfil `demo` (ver [`demo.md`](demo.md)). Necesitas `curl` y [`jq`](https://jqlang.github.io/jq/).

* Documentación interactiva: http://localhost:8080/swagger-ui.html · contrato: [`openapi.yaml`](openapi.yaml).
* Todas las rutas cuelgan de `/api/v1`. Los errores son `ProblemDetail` (RFC 9457); los de negocio, autenticación y validación del cuerpo llevan un `code` estable (ver [Errores](#errores)).
* La contraseña de las cuentas demo es `Demo-Password-1`.

```bash
B=http://localhost:8080/api/v1
```

## 1. Iniciar sesión

```bash
login() { curl -s -X POST $B/auth/login -H 'Content-Type: application/json' \
  -d "{\"email\":\"$1\",\"password\":\"Demo-Password-1\"}" | jq -r .accessToken; }

ANA=$(login ana@demo.local)      # cliente frecuente
LUIS=$(login luis@demo.local)    # cliente nuevo
ADMIN=$(login admin@demo.local)  # administrador
```

La respuesta es `{"accessToken": "...", "tokenType": "Bearer", "expiresIn": 3600}`. El token se envía en `Authorization: Bearer <token>` y dura 1 hora.

## 2. Buscar productos

Parámetros combinables: `q` (texto en nombre o SKU), `categoryId`, `minPrice`, `maxPrice`, `active` (solo efecto para ADMIN), `createdFrom`, `createdTo`, `page`, `size` (máx. 100), `sort=campo,asc|desc` (`name`, `price`, `sku`, `createdAt`).

```bash
curl -s "$B/products?q=mouse&maxPrice=50&sort=price,asc" -H "Authorization: Bearer $ANA" | jq '.content[] | {id, sku, name, price}'
# {"id":3,"sku":"MOU-001","name":"Mouse inalámbrico","price":24.50}
```

Resolver un id por SKU (se usa en los pasos siguientes):

```bash
pid() { curl -s "$B/products?q=$1" -H "Authorization: Bearer $ANA" | jq -r '.content[0].id'; }
MOUSE=$(pid MOU-001); AUDIO=$(pid HDP-001); CAFE=$(pid COF-001)
```

## 3. Ver la promoción vigente

```bash
curl -s $B/promotions/active -H "Authorization: Bearer $ANA" | jq
# {"id":1,"startsAt":"...","endsAt":"...","basePct":10.00,"randomPct":50.00,"frequentBonusPct":5.00,"frequentMinOrders":3,"frequentWindowDays":90}
```

Si no hay ninguna promoción en vigor responde **204 sin cuerpo**.

## 4. Cotizar sin comprar

`/orders/quote` calcula precio y descuentos **sin guardar nada ni tocar el stock**. Solo para carritos estándar (el pedido aleatorio se conoce al crearlo, porque el servidor elige los productos).

```bash
curl -s -X POST $B/orders/quote -H "Authorization: Bearer $ANA" -H 'Content-Type: application/json' \
  -d "{\"items\":[{\"productId\":$AUDIO,\"quantity\":2}]}" | jq .pricing
# subtotal 179.80 · RANGE_BASE 10 % (17.98) + FREQUENT_CUSTOMER 5 % (8.99) · total 152.83
```

## 5. Crear una orden (idempotente)

`Idempotency-Key` (un UUID por intención de compra) es **obligatorio**. Si el cliente reintenta por un corte de red, usa la misma clave: el servidor devuelve la orden original en vez de crear otra.

```bash
KEY=$(uuidgen)
BODY="{\"items\":[{\"productId\":$AUDIO,\"quantity\":2}]}"

curl -s -i -X POST $B/orders -H "Authorization: Bearer $LUIS" -H "Idempotency-Key: $KEY" \
  -H 'Content-Type: application/json' -d "$BODY" | head -1
# HTTP/1.1 201          <- creada

curl -s -i -X POST $B/orders -H "Authorization: Bearer $LUIS" -H "Idempotency-Key: $KEY" \
  -H 'Content-Type: application/json' -d "$BODY" | head -1
# HTTP/1.1 200          <- reintento: misma orden, sin tomar stock otra vez

curl -s -X POST $B/orders -H "Authorization: Bearer $LUIS" -H "Idempotency-Key: $KEY" \
  -H 'Content-Type: application/json' -d "{\"items\":[{\"productId\":$AUDIO,\"quantity\":3}]}" | jq '{status,code}'
# {"status":422,"code":"idempotency_key_reused"}   <- misma clave con otro contenido
```

La orden devuelta incluye el desglose: `subtotal`, `discountTotal`, `total` y `discounts[]` con `ruleCode` (`RANGE_BASE`, `RANDOM_ORDER`, `FREQUENT_CUSTOMER`), `percent` y `amount`.

## 6. Pedido aleatorio

El servidor elige entre 1 y 5 productos activos con stock (1–3 unidades de cada uno). `itemCount` es opcional (por defecto 3).

```bash
curl -s -X POST $B/orders/random -H "Authorization: Bearer $LUIS" -H "Idempotency-Key: $(uuidgen)" \
  -H 'Content-Type: application/json' -d '{"itemCount":2}' | jq '{type, subtotal, discountTotal, total, discounts: [.discounts[] | {ruleCode, percent}]}'
# RANDOM_ORDER 50 %  (+ FREQUENT_CUSTOMER 5 % si el cliente ya es frecuente)
```

## 7. Stock insuficiente

```bash
curl -s -X POST $B/orders -H "Authorization: Bearer $LUIS" -H "Idempotency-Key: $(uuidgen)" \
  -H 'Content-Type: application/json' -d "{\"items\":[{\"productId\":$CAFE,\"quantity\":3}]}" | jq '{status,code,detail}'
# {"status":409,"code":"insufficient_stock", ...}   (COF-001 tiene stock 2)
```

No se crea ninguna orden y el stock no cambia.

## 8. Consultar y cancelar

```bash
curl -s "$B/orders?size=5&sort=createdAt,desc" -H "Authorization: Bearer $LUIS" | jq '.content[] | {id,status,type,total}'
curl -s -X POST $B/orders/<id>/cancel -H "Authorization: Bearer $LUIS"   # repone el stock, una sola vez
```

Un cliente solo ve y cancela **sus** órdenes; las de otros devuelven 404. El ADMIN ve todas. No existe `DELETE`: borrar una orden equivale a **cancelarla** (estado `CANCELLED`) para conservar el historial.

## 9. Reportes y auditoría (ADMIN)

```bash
curl -s "$B/reports/top-products?limit=5"  -H "Authorization: Bearer $ADMIN" | jq -c '.[] | {sku, unitsSold}'
curl -s "$B/reports/top-customers?limit=5" -H "Authorization: Bearer $ADMIN" | jq -c '.[] | {email, orders}'
curl -s  $B/reports/active-products        -H "Authorization: Bearer $ADMIN" | jq length
curl -s "$B/audit-logs?action=LOGIN_FAILED&size=5" -H "Authorization: Bearer $ADMIN" | jq '.content[] | {occurredAt, action, actorName, requestId}'
```

Filtros de auditoría: `actorId`, `action`, `entityType`, `entityId`, `from`, `to` (ISO-8601). Acciones registradas: `LOGIN_SUCCEEDED`, `LOGIN_FAILED`, `USER_REGISTERED`, `USER_CREATED`, `USER_UPDATED`, `USER_STATUS_CHANGED`, `PASSWORD_CHANGED`, `PRODUCT_CREATED`, `PRODUCT_UPDATED`, `PRODUCT_ACTIVATED`, `PRODUCT_DEACTIVATED`, `CATEGORY_CREATED`, `STOCK_ADJUSTED`, `PROMOTION_CREATED`, `PROMOTION_UPDATED`, `ORDER_PLACED`, `ORDER_CANCELLED`.

## Errores

Forma: `{"status": 409, "title": "...", "detail": "...", "code": "insufficient_stock", "requestId": "..."}`. En la validación del cuerpo (400) se añade `errors: [{field, message}]`. El `requestId` es el mismo que sale en el header `X-Request-Id` y en los logs del servidor.

| HTTP | `code` | Cuándo |
|---|---|---|
| 400 | `validation_failed` | Cuerpo con campos inválidos (con `errors[]`) |
| 400 | `invalid_sort`, `version_required` | Orden por un campo no permitido; editar una promoción sin `version` |
| 400, 405 | *(sin `code`)* | Petición que no llega al caso de uso: JSON malformado, parámetro fuera de rango o de otro tipo, falta `Idempotency-Key`, método no permitido. Guíate por `status` y `detail` |
| 401 | `unauthorized` | Falta el token, expiró o es inválido; login con credenciales erróneas |
| 403 | `forbidden` | El rol no permite la operación |
| 404 | `order_not_found`, `product_not_found`, … | No existe, o no es tuyo (órdenes) |
| 409 | `insufficient_stock` | Un producto no tiene stock suficiente |
| 409 | `concurrent_modification` | Edición con una `version` vieja (producto, promoción) |
| 409 | `sku_taken`, `email_taken` | Duplicado de SKU o correo |
| 409 | `promotion_overlap` | Otra promoción activa se solapa con esa ventana |
| 422 | `idempotency_key_reused` | Misma `Idempotency-Key` con otro contenido |
| 422 | `product_unavailable`, `no_products_available`, `cannot_change_own_role`, … | Regla de negocio incumplida |

La lista completa y estable de códigos está en el código fuente (`BusinessRuleException`, `ConflictException`, `NotFoundException`).

## Permisos por rol

| Recurso | Anónimo | CUSTOMER | ADMIN |
|---|---|---|---|
| `POST /auth/login`, `POST /auth/register` | ✅ | ✅ | ✅ |
| `GET /auth/me`, `PATCH /auth/password` | — | ✅ | ✅ |
| `GET /products`, `/products/{id}`, `/categories` | — | ✅ (solo activos) | ✅ (todos) |
| Crear/editar/activar/desactivar productos, crear categorías | — | — | ✅ |
| `GET /promotions/active` | — | ✅ | ✅ |
| Listar/ver/crear/editar promociones | — | — | ✅ |
| `POST /orders`, `/orders/random`, `/orders/quote` | — | ✅ | ✅ |
| `GET /orders`, `/orders/{id}`, `POST /orders/{id}/cancel` | — | ✅ (solo propias) | ✅ (todas) |
| `/inventory/**` (stock, ajustes, kardex) | — | — | ✅ |
| `/reports/**` | — | — | ✅ |
| `/audit-logs` | — | — | ✅ |
| `/users/**` | — | — | ✅ |
| Salud (`/actuator/health`), Swagger | ✅ | ✅ | ✅ |

La regla viene de `SecurityConfig` (rutas) y de `@PreAuthorize("hasRole('ADMIN')")` en cada controlador; la propiedad de las órdenes la comprueba `OrderService`.
