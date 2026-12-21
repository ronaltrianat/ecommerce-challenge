# Documentación

Punto de entrada a todo lo que no es código. Si es tu primera vez, empieza por el [README principal](../README.md).

| Quiero… | Documento |
|---|---|
| Entender el sistema (diagramas, flujo de orden, estados, modelo de datos, operación, CI/CD, por dónde leer el código) | [`architecture.md`](architecture.md) |
| Ver por qué se decidió cada cosa | [`adr/`](adr/README.md) — 14 decisiones, con un resumen «de un vistazo» |
| Saber cómo se interpretó el enunciado, el glosario español/inglés y las limitaciones | [`supuestos.md`](supuestos.md) |
| Probar el API con `curl`, ver los errores y los permisos por rol | [`guia-api.md`](guia-api.md) |
| Saber qué variable configura qué | [`configuracion.md`](configuracion.md) |
| Ejecutar las pruebas y saber qué regla verifica cada una | [`pruebas.md`](pruebas.md) |
| Revisar la seguridad: qué se protege y qué no | [`seguridad.md`](seguridad.md) |
| Ver los datos demo y el guion del video | [`demo.md`](demo.md) |
| Grabar el video: textos en pantalla y narración por escena | [`video-guion.md`](video-guion.md) |
| Consultar el contrato del API (verificado por una prueba) | [`openapi.yaml`](openapi.yaml) |
| Ver el esquema de la base de datos (volcado legible de las migraciones) | [`db/schema.sql`](db/schema.sql) |

Los archivos `openapi.yaml` y `db/schema.sql` son **generados**: no se editan a mano (ver [`CONTRIBUTING.md`](../CONTRIBUTING.md)).
