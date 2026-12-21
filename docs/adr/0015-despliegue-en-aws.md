# ADR-0015: Despliegue en AWS

* Estado: Propuesta (no implementada; el alcance de la entrega termina en imágenes publicadas, ver [ADR-0013](0013-ci-cd-y-contenedores.md))
* Fecha: 2026-12-21

## Contexto
Hoy el sistema corre con `docker compose` (`db`, `api`, `web`). El API no guarda estado en memoria, la autenticación es JWT y la configuración llega por variables de entorno, así que la mayor parte se puede llevar a AWS sin tocar el código. La pregunta es qué servicios usar, qué hay que cambiar y si conviene sustituir los eventos de la aplicación por colas (SQS).

## Decisión

```mermaid
flowchart LR
    user["Navegador"] --> dns["Route 53"]
    dns --> cdn["CloudFront + WAF"]
    cdn -->|"/*"| s3["S3: Angular compilado"]
    cdn -->|"/api/*"| alb["Application Load Balancer"]
    alb --> api["ECS Fargate: API<br/>2 o más tareas en 2 zonas"]
    api --> rds[("RDS PostgreSQL 17<br/>Multi-AZ")]
    secrets["Secrets Manager"] -.-> api
    api -.-> cw["CloudWatch"]
    gha["GitHub Actions (OIDC)"] -.->|"imagen"| ecr["ECR"]
    ecr -.-> api
```

El API y la base de datos van en subredes privadas; el balanceador solo acepta tráfico de CloudFront.

| Hoy | En AWS |
|---|---|
| Contenedor `web` (nginx) | S3 + CloudFront |
| Contenedor `api` | ECS Fargate con autoescalado |
| Contenedor `db` | RDS PostgreSQL 17 (admite las extensiones `btree_gist` y `pg_trgm`) |
| Archivo `.env` | Secrets Manager (claves) y Parameter Store (resto) |
| GHCR | ECR |
| `docker compose up` | Infraestructura como código (Terraform o CDK) y despliegue desde GitHub Actions con OIDC, sin claves de acceso fijas |

### Cambios necesarios

| Cambio | Motivo | Tipo |
|---|---|---|
| Retirar nginx | Depende del DNS de Docker (`127.0.0.11`) y del nombre `api`. Las cabeceras de seguridad pasan a una política de CloudFront y el retorno a `index.html` a una función de CloudFront limitada al origen S3 (las páginas de error globales ocultarían los 404 del API). | Infraestructura |
| Añadir el dominio público a `CORS_ORIGINS` | El TLS termina antes del API, que recibe HTTP y respondería 403 en las escrituras. | Configuración |
| `SPRING_PROFILES_ACTIVE` vacío | El perfil `demo` crea cuentas con contraseña conocida. | Configuración |
| Ejecutar Flyway como paso del pipeline | Controlar las migraciones y separar permisos. Los cambios de esquema deben ser compatibles con la versión anterior (expandir y después contraer). | Código y pipeline |
| Dimensionar conexiones | Cada tarea abre hasta 10; el total no debe superar el límite de RDS. RDS Proxy si el escalado lo exige. | Configuración |
| Limitar intentos de login con WAF y desactivar Swagger | Hoy no hay límite de peticiones y la documentación del API es pública. | Infraestructura y configuración |
| Logs en JSON, métricas, trazas y alarmas | Operar sin entrar a los contenedores. El balanceador comprueba `/actuator/health/readiness`. | Configuración y código (métricas) |

### Colas: qué se queda síncrono y qué no

* **Auditoría: se queda en la transacción** ([ADR-0004](0004-auditoria-por-eventos.md)). Publicar en SQS después del commit puede perder el registro si el envío falla; publicar antes puede auditar algo que luego se revierte.
* **Crear pedidos: se queda síncrono** ([ADR-0006](0006-concurrencia-de-stock.md)). El cliente necesita saber al momento si hay stock. Una cola obligaría a introducir estados pendiente, confirmado y rechazado; se justificaría con pagos externos o picos muy altos.
* **Efectos secundarios: colas, cuando exista un consumidor** (correos, notificaciones, analítica, copia de la bitácora en S3 con Object Lock). Se usaría el patrón *transactional outbox*:

```mermaid
flowchart LR
    tx["Transacción: pedido + fila en outbox"] --> relay["Publicador de outbox"]
    relay --> bus["SNS o EventBridge"]
    bus --> q["SQS"]
    q --> consumer["Consumidor idempotente"]
    q -.->|"reintentos agotados"| dlq["Cola de mensajes fallidos"]
```

### Orden de implantación
1. CloudFront, S3, ECS, RDS, secretos y pipeline.
2. Alta disponibilidad, WAF, copias de seguridad y observabilidad.
3. Outbox y colas, cuando haya un consumidor real.

## Alternativas descartadas
* **EKS:** demasiada operación para un solo servicio.
* **Lambda:** arranque en frío de la JVM y gestión de conexiones a la base de datos más compleja.
* **SQS en lugar de la auditoría transaccional:** pierde la garantía de que cambio y registro ocurren juntos.

## Consecuencias
* (+) Se reutiliza la imagen del API; los cambios en el código son pocos.
* (+) La bitácora copiada a un almacén con Object Lock cubriría el hueco del `TRUNCATE` descrito en el ADR-0004.
* (−) Hay coste fijo aunque no haya tráfico (balanceador, base de datos Multi-AZ, salida a Internet desde las subredes privadas).
* (−) El outbox añade una tabla, un proceso publicador y consumidores idempotentes que hay que operar.
* (−) Es una propuesta: no se ha desplegado ni probado en AWS.
