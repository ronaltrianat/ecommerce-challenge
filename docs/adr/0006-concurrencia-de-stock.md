# ADR-0006: Concurrencia de stock con UPDATE condicional atómico

* Estado: Aceptada
* Fecha: 2026-12-20

## Contexto
Dos clientes compran la última unidad a la vez. Leer el stock, comprobar en Java y escribir es un «comprobar y luego actuar» no atómico: dos transacciones leen la misma unidad disponible y ambas la descuentan (actualización perdida, sobreventa), incluso con `READ COMMITTED`. Opciones: bloqueo pesimista `SELECT … FOR UPDATE`, bloqueo optimista con `@Version`, o una sentencia atómica.

## Decisión
Cada línea hace `UPDATE inventory SET quantity_on_hand = quantity_on_hand - :q WHERE product_id = :id AND quantity_on_hand >= :q`; 0 filas afectadas significa stock insuficiente (409) y se revierte toda la orden. Las filas se bloquean **ordenadas por `product_id`** para evitar interbloqueos entre órdenes que comparten productos. `CHECK (quantity_on_hand >= 0)` es la última defensa. Nivel de aislamiento por defecto (`READ COMMITTED`): suficiente porque la condición se evalúa dentro del propio UPDATE. `@Version` no se usa en el stock. Sí en las entidades JPA: en productos y promociones detecta ediciones simultáneas (el cliente envía la `version` que leyó); en órdenes impide que dos cancelaciones a la vez repongan el stock dos veces; en usuarios protege solo escrituras concurrentes, porque su API no expone la `version`.

## Consecuencias
* (+) Sin reintentos ni bloqueos largos; correcto con cualquier número de instancias del API.
* (+) Probado con hilos reales: `OrderConcurrencyIT` (50 hilos sobre stock 10 → exactamente 10 órdenes) y un test de interbloqueo que **falla** si se quita el orden por id (se verificó por mutación: PostgreSQL responde `deadlock detected`).
* (−) Una orden con muchas líneas mantiene bloqueos hasta el commit; aceptable para órdenes de pocas líneas.
