# ADR-0003: Autenticación con JWT sin estado

* Estado: Aceptada
* Fecha: 2026-12-20

## Contexto
El frontend es una SPA y el API debe poder replicarse sin sesión compartida. Se necesita login, roles y gestión de usuarios.

## Decisión
JWT HS256 emitido por el propio API y validado con `oauth2-resource-server` (Nimbus), sin librería JWT adicional. Contraseñas con BCrypt a través de `DelegatingPasswordEncoder` (prefijo `{bcrypt}`, permite migrar el algoritmo). Duración 1 h. El secreto llega por entorno y debe tener ≥ 32 caracteres: **el API no arranca sin él**. Los roles viajan en el claim `roles`. En el navegador el token se guarda en memoria con respaldo en `sessionStorage`.

## Consecuencias
* (+) Sin sesión de servidor; encaja con réplicas y con el proxy nginx.
* (−) Un token no se puede revocar antes de expirar: **un usuario deshabilitado conserva acceso hasta 1 h**. Mitigación futura: lista de revocación o tokens de vida corta con refresh. Se documenta como limitación.
* (−) `sessionStorage` es legible por JavaScript: un XSS expone el token. Alternativa (cookie `HttpOnly` + CSRF) descartada por añadir complejidad; la mitigación es no renderizar HTML no confiable (Angular escapa por defecto) y limitar la vida del token.
* No se implementa limitación de tasa (rate limiting): se haría en el proxy o gateway, fuera del alcance.
