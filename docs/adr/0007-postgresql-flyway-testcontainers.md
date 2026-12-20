# ADR-0007: PostgreSQL, Flyway y Testcontainers (sin H2)

* Estado: Aceptada
* Fecha: 2026-12-20

## Contexto
El diseño usa características propias de PostgreSQL: `EXCLUDE USING gist`, `jsonb`, índices trigram, `timestamptz`, triggers. H2 las emularía mal o no las tendría, y los tests pasarían con un comportamiento distinto al de producción.

## Decisión
PostgreSQL 17 en todos los entornos. Esquema versionado con Flyway (`V1__schema.sql`; nunca se edita una migración aplicada, se añade otra). `ddl-auto=validate`: Hibernate comprueba, no crea. Los tests de integración arrancan un PostgreSQL real con Testcontainers. Los datos demo viven en una ubicación Flyway aparte (`db/demo`) que solo se carga con el perfil `demo`.

## Consecuencias
* (+) Los tests ejercitan las mismas restricciones que producción (hay un test por cada una en `SchemaConstraintsIT`).
* (−) Los tests de integración necesitan Docker y tardan más que con una BD en memoria. Se mitiga reutilizando el contexto de Spring (y su contenedor) entre clases de prueba.
