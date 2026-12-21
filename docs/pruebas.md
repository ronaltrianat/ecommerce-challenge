# Guía de pruebas

## Resumen

| Nivel | Cantidad | Herramienta | ¿Necesita Docker? | Comando |
|---|---|---|---|---|
| Unitarias backend | 51 | JUnit 5, AssertJ | No | `cd backend && ./mvnw test` |
| Integración, concurrencia, esquema, contrato, demo backend | 89 | Testcontainers (PostgreSQL 17 real) | **Sí** | `cd backend && ./mvnw verify` |
| Arquitectura | 17 (incluidas en las 51) | ArchUnit | No | `./mvnw test` |
| Unitarias frontend | 128 en 31 archivos | Vitest | No | `cd frontend && npm test` |
| End-to-end | 6 | Playwright | Sí (stack levantado) | `cd frontend && npx playwright test` |

Recuentos medidos en la última ejecución completa (`./mvnw verify` y `npm test`); si añades pruebas, cámbialos aquí.

`./mvnw verify` es **la puerta de calidad completa** (unitarias + integración + cobertura + Checkstyle + SpotBugs). Necesita `JWT_SECRET` definido, aunque las pruebas usan su propia clave: `export JWT_SECRET=local-test-only-0123456789abcdef0123`.

## Tiempos orientativos

Medidos en una máquina de desarrollo con las imágenes Docker ya descargadas; en CI son mayores.

| Qué | Tiempo |
|---|---|
| `./mvnw verify` completo | ≈ 1 min (1:03 y 1:05 medidos) |
| `./mvnw test` (solo unitarias) | pocos segundos |
| `npm test` | ≈ 6 s (medido sin otra carga; la primera vez tras `npm ci` puede ser algo mayor) |
| `npm run build` | ≈ 6 s |
| E2E (6 pruebas, contra el stack) | ≈ 5 s |

## Qué prueba cada regla de negocio

| Regla | Dónde se prueba |
|---|---|
| 10 % dentro de la ventana | `DiscountEngineTest#insideTheWindow`, `OrderFlowIT#standardOrderInsideThePromotionGetsTenPercentAndTakesStock` |
| 50 % del pedido aleatorio **reemplaza** al 10 % | `DiscountEngineTest#randomOrderReplacesTheBaseDiscountInsteadOfAddingToIt`, `OrderFlowIT#randomOrderGetsFiftyPercentAndTheServerChoosesTheProducts` |
| +5 % cliente frecuente se **suma** (15 % / 55 %) | `DiscountEngineTest#frequentCustomerBonusIsAdditiveAndListedSeparately`, `OrderFlowIT#frequentCustomerGetsAnExtraFivePointsOnTopOfEitherDiscount` |
| 2 órdenes recientes no bastan para ser frecuente | `OrderFlowIT#aCustomerWithOnlyTwoRecentOrdersIsNotFrequent` |
| Bordes de la ventana `[inicio, fin)` | `DiscountEngineTest#windowBoundaries` |
| Fuera de la ventana no hay descuento (incluido el aleatorio) | `DiscountEngineTest#discountsOnlyApplyWhenTheOrderIsRegisteredInsideTheWindow`, `OrderFlowIT#ordersOutsideAnyPromotionPayFullPrice` |
| El desglose suma el descuento; redondeo | `DiscountEngineTest#breakdownAlwaysAddsUpToTheOrderDiscount` |
| Política de apilamiento intercambiable | `DiscountEngineTest#swappingTheStackingPolicyChangesTheReadingOfTheStatement` |
| El servidor arma el pedido aleatorio (determinista con semilla) | `RandomBasketPlannerTest` (7 pruebas) |
| Sin sobreventa con 50 compradores y 10 unidades | `OrderConcurrencyIT#fiftyBuyersCompeteForTenUnitsAndExactlyTenWin` |
| Sin interbloqueos entre órdenes con productos solapados | `OrderConcurrencyIT#ordersWithOverlappingProductsInDifferentOrderNeverDeadlock` |
| Reintento con la misma clave (también en carrera) | `OrderFlowIT#retryingWithTheSameKeyReturnsTheOriginalOrderWithoutTakingStockTwice`, `OrderConcurrencyIT#identicalRequestsRacingWithTheSameKeyCreateOneOrderAndAllGetIt` |
| Misma clave, otro contenido → 422 | `OrderFlowIT#reusingAKeyForADifferentRequestIsRejected` |
| Cancelar repone el stock una sola vez | `OrderFlowIT#cancellingReturnsTheStockOnceAndOnlyOnce`, `OrderConcurrencyIT#simultaneousCancellationsReturnTheStockOnce` |
| Stock insuficiente no deja rastro | `OrderFlowIT#insufficientStockRejectsTheWholeOrderAndLeavesNothingBehind` |
| El precio queda congelado en la orden | `OrderFlowIT#theOrderKeepsThePriceItWasBoughtAtEvenIfTheCatalogChangesLater` |
| Un cliente no ve órdenes ajenas | `OrderFlowIT#customersCannotSeeOrCancelOthersOrders` |
| Restricciones de BD (stock ≥ 0, total coherente, promociones sin solape, bitácora append-only…) | `SchemaConstraintsIT` (11) |
| Auditoría de cada operación | `AuditApiIT` (7) |
| Más logins simultáneos que conexiones en el pool: ninguno falla y todos se auditan | `AuthApiIT#moreSimultaneousLoginsThanPooledConnectionsAllSucceed` |
| El carrito no pasa de un usuario al siguiente en la misma pestaña | `basket.store.spec.ts`, `e2e/orders.spec.ts` |
| La web funciona con un `WEB_PORT` distinto de 4200 | job `e2e` de CI (usa el 4300) |
| Reportes y desempates | `ReportApiIT` (5) |
| Login, roles, JWT | `AuthApiIT` (13), `JwtServiceTest` (4), `UserAdminApiIT` (5) |
| Los datos demo producen lo que muestra el video | `DemoDataIT` (4) |
| Límites entre módulos, capas, pureza del motor | `ArchitectureTest` (17) |
| El API real coincide con `docs/openapi.yaml` | `OpenApiContractIT` |

Los nombres de método están en inglés a propósito: se leen como especificación.

## Umbrales de calidad que rompen el build

| Control | Umbral | Dónde |
|---|---|---|
| Cobertura JaCoCo, global | ≥ 80 % líneas, ≥ 65 % ramas | `backend/pom.xml` |
| Cobertura JaCoCo, `promotions.domain.pricing` | ≥ 95 % líneas, ≥ 90 % ramas | `backend/pom.xml` |
| Checkstyle | severidad `error` = fallo; reglas en `backend/config/checkstyle.xml` | `verify` |
| SpotBugs | esfuerzo `Max`, umbral `Medium`; exclusiones justificadas en `backend/config/spotbugs-exclude.xml` | `verify` |
| ESLint / Prettier | sin avisos (`npm run lint`, `npm run format:check`) | CI |
| Deriva del cliente API | `npm run api:check` | CI |
| Trivy | falla con HIGH/CRITICAL que tengan corrección | CI |

El informe de cobertura queda en `backend/target/site/jacoco/index.html`.

## Cómo se ejecutan los e2e

```bash
cp .env.example .env && docker compose up --build --wait   # stack con datos demo
cd frontend && npm ci
npx playwright install chromium                             # una vez
E2E_BASE_URL=http://localhost:4200 npx playwright test
```

Si ya tienes Chrome instalado, `E2E_BROWSER_CHANNEL=chrome` evita descargar Chromium. Los e2e **modifican datos** (crean un producto y órdenes): para repetir la demo desde cero, `docker compose down -v`.

## Medir mutación de las pruebas (hecho a mano, no en CI)

Se comprobó que dos pruebas fallan si se rompe lo que protegen: quitar el orden por `product_id` de los bloqueos hace que `OrderConcurrencyIT` reciba `deadlock detected` de PostgreSQL, y una dependencia entre módulos o un `import` de Spring en el motor de descuentos hace fallar `ArchitectureTest`.
