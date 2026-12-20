# ADR-0005: Política de descuentos y ventana de tiempo

* Estado: Aceptada
* Fecha: 2026-12-20

## Contexto
El enunciado dice: 10 % en un rango de fechas parametrizable; 50 % para un «pedido aleatorio» registrado dentro del rango; +5 % para cliente frecuente. No dice si el 50 % reemplaza o se suma al 10 %, ni cuándo es «frecuente».

## Decisión
* **El 50 % reemplaza al 10 %** (no se apilan); **el +5 % se suma** como puntos porcentuales: 10 %, 50 %, 15 %, 55 %. Decisión tomada y confirmada por quien implementa la prueba (el enunciado no lo aclara).
* Reglas puras en `promotions.domain.pricing` (sin Spring, JPA ni reloj): `RangeBaseRule`, `RandomOrderRule`, `FrequentCustomerRule`, combinadas por una `StackingPolicy` intercambiable (`HighestBasePlusAdditivePolicy` por defecto, `CascadingPolicy` como alternativa probada).
* Ventana semiabierta `[starts_at, ends_at)`, hora del servidor en UTC, `Clock` inyectable. Una sola promoción activa por instante (restricción `EXCLUDE` en PostgreSQL).
* Cliente frecuente: ≥ 3 órdenes no canceladas en 90 días, sin contar la actual; los tres valores son parámetros de la promoción. Solo se evalúa dentro de la ventana.
* Redondeo `HALF_UP` a 2 decimales **una sola vez** sobre el descuento de la orden; la última línea del desglose absorbe el resto.
* El pedido aleatorio lo arma el **servidor** (1–5 productos activos con stock, 1–3 unidades), para que el cliente no pueda elegir su descuento. Fuera de la ventana se permite, con 0 %.

## Consecuencias
* (+) Cambiar a descuentos encadenados es cambiar una clase (`CascadingPolicy`), no reescribir reglas. El motor tiene ≥ 95 % de cobertura de líneas y tests en cada borde (inicio, fin, un milisegundo antes/después, zona horaria, redondeo).
* (−) Si el negocio quisiera otro significado de «frecuente» o de «aleatorio», es una decisión de producto; está listada en `supuestos.md`.
