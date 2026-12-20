# ADR-0009: Reportes con SQL directo (modelo de lectura)

* Estado: Aceptada
* Fecha: 2026-12-20

## Contexto
Los tres reportes (productos activos, top 5 vendidos, top 5 clientes) son agregaciones que cruzan órdenes, ítems, productos y usuarios. Hacerlas con entidades JPA obligaría a cargar grafos o a violar los límites de módulo.

## Decisión
Un `ReportService` con `JdbcClient` y SQL explícito, solo lectura, solo ADMIN. Definiciones: «más vendido» = unidades en órdenes no canceladas; «cliente frecuente» = número de órdenes no canceladas. Desempates deterministas (ingresos, luego id) para que el ranking sea estable y testeable. Límite 1–50 y rango de fechas opcional.

## Consecuencias
* (+) Una consulta por reporte, plan visible, fácil de afinar con índices.
* (−) Conoce nombres de tablas de otros módulos; es la excepción de ADR-0001, protegida por `ReportApiIT`.
