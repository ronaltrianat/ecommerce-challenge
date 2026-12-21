# ADR-0014: Estrategia de pruebas

* Estado: Aceptada
* Fecha: 2026-12-20

## Contexto
Los puntos de mayor riesgo son las reglas de descuento (ambiguas y con bordes de tiempo), la consistencia del stock bajo concurrencia, la idempotencia y los límites entre módulos. El enunciado exige pruebas unitarias; para un arquitecto interesa además demostrar *dónde* y *por qué* se prueba cada cosa.

## Decisión
Pirámide con énfasis en lo que puede romper dinero o datos:

1. **Unitarias puras** para la lógica sin I/O: el motor de descuentos (`promotions.domain.pricing` es Java puro, sin Spring, JPA ni reloj), el planificador de pedido aleatorio (con `RandomGenerator` inyectado y semilla fija) y el JWT. Tablas de casos y bordes exactos (inicio, fin, un milisegundo antes y después, zona horaria, redondeo).
2. **Integración contra PostgreSQL real** (Testcontainers `postgres:17-alpine`), sin H2 (ADR-0007): flujos HTTP completos, cada restricción del esquema y los reportes. Las clases `*IT` las ejecuta `failsafe` en `verify`; las `*Test`, `surefire`.
3. **Concurrencia con hilos reales** en la base real: 50 compradores sobre 10 unidades, órdenes con productos solapados en orden inverso, la misma clave de idempotencia en carrera y cancelaciones simultáneas. Se comprobó por mutación que la prueba de interbloqueo falla (PostgreSQL responde `deadlock detected`) si se quita el orden de los bloqueos.
4. **Arquitectura como código** (ArchUnit): límites entre módulos, capas, `@Transactional` solo en `application`, pureza del motor.
5. **Contrato**: el API real debe coincidir con `docs/openapi.yaml` (versionado); el cliente del frontend se genera de él y CI detecta la deriva.
6. **Frontend**: Vitest para lógica y componentes clave; 6 pruebas e2e con Playwright contra el stack real.
7. **Umbrales que rompen el build**: JaCoCo ≥ 80 % líneas / 65 % ramas global y ≥ 95 % / 90 % en el motor de descuentos; Checkstyle y SpotBugs sin hallazgos.

Los nombres de las pruebas describen la regla («`randomOrderReplacesTheBaseDiscountInsteadOfAddingToIt`»). [`docs/pruebas.md`](../pruebas.md) mapea cada regla de negocio a su prueba.

## Consecuencias
* (+) Las reglas ambiguas del enunciado quedan fijadas como especificación ejecutable.
* (+) Un cambio de lectura (por ejemplo, descuentos encadenados) rompe pruebas concretas y visibles.
* (−) Las pruebas de integración requieren Docker y duplican el tiempo frente a una BD en memoria (≈ 1 min en total).
* (−) El e2e solo se ejecuta con Chrome/Chromium; Firefox y WebKit no se probaron.
* No se usa mutation testing automatizado (PIT) en CI: se hicieron comprobaciones de mutación manuales: quitar el orden de bloqueos (lo detecta `OrderConcurrencyIT`) y violar un límite entre módulos o la pureza del motor (lo detecta `ArchitectureTest`).
