# Registro de decisiones de arquitectura (ADR)

Formato MADR simplificado: contexto → decisión → consecuencias. Una decisión que cambia se **reemplaza** con un ADR nuevo; no se reescribe el anterior.

## Las decisiones más importantes, de un vistazo

| Si te preguntas… | La respuesta corta | ADR |
|---|---|---|
| ¿Por qué un monolito y no microservicios? | Una transacción cubre orden + stock + descuento; los módulos ya están separados y verificados | [0001](0001-monolito-modular.md) |
| ¿El 50 % se suma al 10 %? | No: lo reemplaza. El +5 % de cliente frecuente sí se suma (15 % / 55 %) | [0005](0005-politica-de-descuentos.md) |
| ¿Cómo evitan vender lo que no hay? | `UPDATE` condicional atómico + bloqueo ordenado + `CHECK` en la BD | [0006](0006-concurrencia-de-stock.md) |
| ¿Qué pasa si el cliente reintenta una compra? | `Idempotency-Key`: devuelve la orden original, no duplica | [0008](0008-versionado-api-y-errores.md) |
| ¿Qué se audita y cómo se garantiza? | Todo cambio, en la misma transacción; tabla append-only | [0004](0004-auditoria-por-eventos.md) |
| ¿Por qué no H2 en las pruebas? | El esquema usa funciones propias de PostgreSQL que hay que probar de verdad | [0007](0007-postgresql-flyway-testcontainers.md) |
| ¿Cómo se desplegaría en AWS? | ECS Fargate + RDS + CloudFront; la auditoría y el pedido siguen síncronos (propuesta) | [0015](0015-despliegue-en-aws.md) |

## Índice completo

Un ADR que cambia se **reemplaza** con otro nuevo; no se reescribe el anterior.

| # | Decisión |
|---|---|
| [0001](0001-monolito-modular.md) | Monolito modular por funcionalidad |
| [0002](0002-java-25-spring-boot-4.md) | Java 25 y Spring Boot 4.1 |
| [0003](0003-autenticacion-jwt.md) | Autenticación con JWT sin estado |
| [0004](0004-auditoria-por-eventos.md) | Auditoría mediante eventos de la aplicación |
| [0005](0005-politica-de-descuentos.md) | Política de descuentos y ventana de tiempo |
| [0006](0006-concurrencia-de-stock.md) | Concurrencia de stock con UPDATE condicional atómico |
| [0007](0007-postgresql-flyway-testcontainers.md) | PostgreSQL, Flyway y Testcontainers (sin H2) |
| [0008](0008-versionado-api-y-errores.md) | API versionada, contrato OpenAPI y errores ProblemDetail |
| [0009](0009-reportes-con-sql.md) | Reportes con SQL directo |
| [0010](0010-monorepo-y-versionado.md) | Monorepo, trunk-based y versionado semántico |
| [0011](0011-frontend-angular.md) | Frontend con Angular 22, signals y cliente generado |
| [0012](0012-sin-lombok-ni-mapstruct.md) | Sin Lombok ni MapStruct |
| [0013](0013-ci-cd-y-contenedores.md) | CI/CD y contenerización |
| [0014](0014-estrategia-de-pruebas.md) | Estrategia de pruebas |
| [0015](0015-despliegue-en-aws.md) | Despliegue en AWS (propuesta) |
