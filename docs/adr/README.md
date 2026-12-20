# Registro de decisiones de arquitectura (ADR)

Formato MADR simplificado: contexto → decisión → consecuencias. Una decisión que cambia se **reemplaza** con un ADR nuevo; no se reescribe el anterior.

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
