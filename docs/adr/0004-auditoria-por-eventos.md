# ADR-0004: Auditoría mediante eventos de la aplicación

* Estado: Aceptada
* Fecha: 2026-12-20

## Contexto
Hay que registrar quién hizo qué y cuándo. Hibernate Envers no ve el UPDATE atómico del stock ni los eventos de login, y acoplaría la bitácora a las entidades.

## Decisión
Los servicios publican un `AuditEvent`. Un listener `@TransactionalEventListener(BEFORE_COMMIT)` lo escribe **en la misma transacción** del cambio: si la operación hace rollback, la auditoría también. Eventos independientes (login correcto o fallido) usan `@EventListener` con `REQUIRES_NEW`, para que un login fallido quede registrado aunque no haya transacción de negocio. La tabla `audit_log` es append-only: un trigger rechaza `UPDATE` y `DELETE` (no `TRUNCATE`). Detalles en `jsonb`, expuestos como objeto JSON. Consulta en `GET /api/v1/audit-logs` (solo ADMIN).

## Consecuencias
* (+) Atómica con el negocio, append-only y filtrable. El kardex de stock (`inventory_movement`) es aparte porque responde a otra pregunta (¿por qué cambió este stock?).
* (−) Cada servicio debe acordarse de publicar el evento; lo cubren los tests de auditoría por módulo.
* (−) Los eventos independientes deben publicarse **fuera** de una transacción: dentro de una, cada petición ocuparía dos conexiones y una ráfaga agotaría el pool. Ocurrió con el login; lo cubre `AuthApiIT#moreSimultaneousLoginsThanPooledConnectionsAllSucceed`.
* (−) Quien tenga acceso directo a la BD como dueño de la tabla podría vaciarla con `TRUNCATE` o deshabilitar el trigger; la inmutabilidad fuerte requeriría un almacén externo (futuro).
