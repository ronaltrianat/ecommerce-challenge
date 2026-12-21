# Seguridad

Resumen en un solo lugar de lo que se hizo, lo que no, y por qué. Las decisiones están en [ADR-0003](adr/0003-autenticacion-jwt.md); aquí se junta lo disperso entre ADRs, `supuestos.md` y `architecture.md`.

## Qué protege el sistema

| Área | Medida | Dónde / cómo se comprueba |
|---|---|---|
| Autenticación | JWT HS256 sin estado, 1 h de vida. Contraseñas con BCrypt (`{bcrypt}`, permite migrar el algoritmo). | `AuthApiIT`, `JwtServiceTest` |
| Secretos | El API **no arranca** sin `JWT_SECRET` de ≥ 32 caracteres. Nada secreto en el repositorio; `.env` está ignorado. gitleaks revisa el historial en CI. | Job `Secret scan` |
| Autorización | Reglas por ruta en `SecurityConfig` + `@PreAuthorize("hasRole('ADMIN')")` en cada controlador administrativo; el resto de rutas, `denyAll`. Matriz en [`guia-api.md`](guia-api.md#permisos-por-rol). | `AuthApiIT`, `UserAdminApiIT` |
| Acceso a datos ajenos | Un cliente no puede ver ni cancelar órdenes de otro: devuelve **404**, no 403, para no revelar que existen. Los productos inactivos también parecen inexistentes para un cliente. | `OrderFlowIT#customersCannotSeeOrCancelOthersOrders` |
| Auto-bloqueo | Un administrador no puede deshabilitarse ni cambiarse el rol a sí mismo. | `UserAdminApiIT` |
| Inyección SQL | Consultas con parámetros enlazados (JPA Specifications, `JdbcClient`); los comodines de `LIKE` se escapan; el orden solo acepta campos de una lista blanca (`invalid_sort`). | `CatalogApiIT` |
| Integridad | Las reglas críticas viven en la base de datos: `CHECK` de stock ≥ 0 y de total coherente, `UNIQUE` de idempotencia, `EXCLUDE` de promociones solapadas, trigger que rechaza `UPDATE` y `DELETE` en la bitácora (no `TRUNCATE`: ver [ADR-0004](adr/0004-auditoria-por-eventos.md)). | `SchemaConstraintsIT` |
| Trazabilidad | Cada petición lleva `X-Request-Id` (se acepta el del cliente solo si cumple `[A-Za-z0-9._-]{1,64}`, si no se genera uno). Sale en los logs, en el header de respuesta y en los errores. Bitácora de auditoría append-only. | `AuditApiIT` |
| Errores | `ProblemDetail` uniforme; incluidos 401/403. No se filtran trazas ni detalles internos. | `AuthApiIT` |
| Navegador | nginx añade `X-Content-Type-Options`, `Referrer-Policy` y `X-Frame-Options: DENY`. CSRF desactivado porque no hay cookies de sesión. CORS con lista explícita de orígenes. | `frontend/nginx.conf`, `SecurityConfig` |
| Contenedores | Ambas imágenes corren sin root (API: uid 10001; web: nginx sin privilegios). Se aplican las actualizaciones del sistema al construirlas. El API no incluye `curl`/`wget`. | `Dockerfile` de cada uno, job Trivy |
| Cadena de suministro | Dependabot (Maven, npm, Docker, Actions), CodeQL (Java y TypeScript), Trivy (HIGH/CRITICAL con corrección), versiones de acciones fijadas por etiqueta. | `.github/` |

## Limitaciones conocidas (decisiones, no olvidos)

| Limitación | Impacto | Qué haría en producción |
|---|---|---|
| **Un JWT no se puede revocar.** Un usuario deshabilitado conserva acceso hasta que su token expira (≤ 1 h). | Ventana de 1 h tras bloquear una cuenta. | Tokens de 5–15 min con *refresh token* rotativo y lista de revocación, o consulta de estado en cada petición. |
| **El token vive en `sessionStorage`**, legible por JavaScript. | Un XSS permitiría robarlo. | Cookie `HttpOnly` + `SameSite` con protección CSRF, y una CSP estricta. Hoy Angular escapa por defecto y no se usa `innerHTML`. |
| **Sin `Content-Security-Policy`** en nginx. | Menos defensa en profundidad ante XSS. | Añadir una CSP con *nonces*. |
| **Sin limitación de tasa en el login.** | La fuerza bruta se registra (`LOGIN_FAILED`) pero no se frena. | Límite por IP y por cuenta en el proxy/gateway. |
| **Swagger UI y `/v3/api-docs` públicos.** | Cualquiera ve el contrato (que no contiene secretos). | `springdoc.api-docs.enabled=false` y `springdoc.swagger-ui.enabled=false` en producción. |
| **HTTP sin TLS** en el compose. | Aceptable en local; el token viajaría en claro en red. | TLS en un proxy de entrada (nginx/Traefik/ingress). |
| **Secreto JWT simétrico** compartido. | Quien lo conoce puede emitir tokens. | Clave asimétrica (RS256/ES256) y rotación. |
| **Cuentas demo con contraseña conocida** (perfil `demo`). | Cualquiera entra como admin si se despliega así. | No usar el perfil `demo` fuera de una demostración. |
| La BD de compose usa una contraseña de ejemplo. | Solo accesible desde `127.0.0.1`. | Secretos gestionados (Vault, Docker/K8s secrets). |

## Qué no se hizo (por alcance)

Recuperación de contraseña por correo, MFA, bloqueo de cuenta por intentos, cifrado de campos en reposo, WAF y escaneo dinámico (DAST). Ninguno lo pide el enunciado.
