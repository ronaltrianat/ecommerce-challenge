# ADR-0008: API versionada, contrato OpenAPI y errores ProblemDetail

* Estado: Aceptada
* Fecha: 2026-12-20

## Contexto
El frontend se genera contra el contrato y los errores deben ser consistentes para poder mostrarse bien.

## Decisión
Prefijo `/api/v1`. Todos los errores (incluidos 401 y 403) son `ProblemDetail` (RFC 9457) con `requestId`. Los de negocio, autenticación y validación del cuerpo llevan además un `code` estable y, en validación, `errors[]` por campo; los que Spring genera antes de llegar al caso de uso (JSON malformado, parámetro o cabecera inválidos, 405) no llevan `code` y se distinguen por `status`. Paginación uniforme (`page`, `size` ≤ 100, `sort` con lista blanca). `docs/openapi.yaml` está versionado y un test falla si el API real difiere (`OpenApiContractIT`); el cliente Angular se genera de ese archivo y CI comprueba que no haya deriva. Operaciones de creación de órdenes exigen `Idempotency-Key` (UUID) y guardan un hash de la petición: misma clave + mismo contenido devuelve la orden original (200); mismo identificador con otro contenido, 422.

## Consecuencias
* (+) El contrato es un artefacto revisable en cada PR; el cliente nunca queda desfasado en silencio.
* (−) Un cambio de API obliga a regenerar dos archivos (`-Dopenapi.update=true` y `npm run api:generate`); la plantilla de PR lo recuerda.
