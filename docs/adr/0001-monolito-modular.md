# ADR-0001: Monolito modular por funcionalidad

* Estado: Aceptada
* Fecha: 2026-12-20

## Contexto
El enunciado pide un servicio de productos, inventario y órdenes. Un equipo pequeño y una entrega de pocos días no justifican microservicios: añadirían red, despliegues múltiples y consistencia eventual en un dominio que necesita una transacción atómica (orden + stock + descuento).

## Decisión
Un único despliegue Spring Boot dividido en módulos por funcionalidad (`users`, `catalog`, `inventory`, `promotions`, `orders`, `reporting`, `audit`). Cada módulo expone solo su paquete `api`; `application` es la única capa con `@Transactional`. Los módulos se referencian entre sí por id, sin relaciones JPA cruzadas. Las reglas se **verifican con ArchUnit** (`ArchitectureTest`), de modo que el límite no depende de la disciplina de nadie.

## Consecuencias
* (+) Una transacción cubre toda la creación de una orden; despliegue y depuración simples.
* (+) Cada módulo podría extraerse a servicio más adelante: ya solo se comunica por `api` y eventos.
* (−) Un solo proceso escala en bloque. Aceptable: el cuello de botella real es la base de datos.
* Excepción documentada: `reporting` y las lecturas de inventario unen tablas con SQL en vez de pasar por `api`; son modelos de lectura y así se evita N+1 y acoplamiento artificial.
