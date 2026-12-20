# ADR-0011: Frontend con Angular 22, signals y cliente generado

* Estado: Aceptada
* Fecha: 2026-12-20

## Contexto
La prueba pide un frontend en NodeJS/TypeScript. Hay que consumir un contrato ya definido sin duplicarlo a mano.

## Decisión
Angular 22 (standalone, sin zone.js, signals, control flow `@if/@for`), rutas perezosas, Angular Material, estado en servicios con signals (sin NgRx). Cliente HTTP **generado con orval** desde `docs/openapi.yaml`. `authInterceptor` y `errorInterceptor` funcionales, `authGuard` y `roleGuard`. Pruebas con Vitest y e2e con Playwright. Producción servida por nginx sin privilegios que hace de proxy de `/api`.

## Consecuencias
* (+) Tipos de DTO siempre alineados con el backend; la UI no puede inventar campos.
* (−) NgRx no se usa: el estado es local a cada funcionalidad. Si apareciera estado compartido complejo (carrito persistente, multitenant), sería la evolución natural.
* La UI refleja las reglas de descuento pero **el servidor es la autoridad**: el cálculo mostrado viene de `/orders/quote`, no se duplica en TypeScript.
