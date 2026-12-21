# Guion del video: textos en pantalla y narración

Material de producción para grabar y editar el video de la entrega. Complementa [`demo.md`](demo.md) (datos y casos). **Duración objetivo: 9–11 minutos.** La narración tiene ≈ 900 palabras (≈ 7 minutos hablando a 130 palabras por minuto); el resto son las acciones en pantalla y las pausas.

## Cómo usar este documento

1. Haz la [preparación](#antes-de-grabar) (5 minutos).
2. Graba **cada escena como un clip separado**. En cada escena tienes: qué hacer (*Acción*), qué decir (*Narración*) y los textos para sobreponer en la edición (*Textos en pantalla*).
3. La narración está escrita para leerla con naturalidad: puedes cambiar palabras, pero conserva los **números** (son los que muestra la pantalla).
4. En la edición pon cada texto 3–5 segundos, abajo a la izquierda, en letra grande y con fondo oscuro semitransparente.

## Antes de grabar

```bash
cd ecommerce-challenge
docker compose down -v && docker compose up --build -d --wait   # datos limpios: la promoción vigente y los rankings salen como en este guion
```

- Entra a http://localhost:4200. Abre **dos ventanas o perfiles de navegador** (una para el administrador y otra para el cliente) para no tener que cerrar sesión cada vez. Contraseña de todas las cuentas: `Demo-Password-1`.
- Zoom del navegador al 110–125 %, pantalla completa (F11), notificaciones desactivadas (GNOME → *No molestar*).
- Ten abiertas, en pestañas: el repositorio en GitHub, Swagger (http://localhost:8080/swagger-ui.html) y una terminal con letra grande.
- **Ensaya una vez todo** y reinicia los datos (`down -v`) antes de la toma final: las órdenes que crees cambian los rankings.
- Si algo falla durante una toma, corta, repite solo esa escena y sigue.

Datos que verás con la base limpia: promoción **10 % / 50 % aleatorio / +5 % frecuente**; 15 productos (1 inactivo `OLD-001`; `COF-001` y `DSK-001` con stock 2); Ana tiene 6 pedidos (cliente frecuente), Luis 1 (nuevo). Producto de ejemplo: **Mouse inalámbrico `MOU-001` = $ 24,50**.

---

## Escena 0 · Apertura (≈ 0:20)

**Acción:** pantalla de título (una diapositiva o la página del repositorio).

**Textos en pantalla:**
- «Prueba técnica PRT-232 · E-commerce»
- «Spring Boot 4.1 · Java 25 · Angular 22 · PostgreSQL 17»
- «Ronal Triana»

**Narración:**
> Hola, soy Ronal Triana. Este es un recorrido por la solución de la prueba PRT-232: un sistema e-commerce con backend en Spring Boot y frontend en Angular. Voy a mostrar que funciona, qué decisiones tomé y cómo las comprobé con pruebas automáticas.

---

## Escena 1 · El repositorio (≈ 1:00)

**Acción:** GitHub → README (bajar por la ruta de lectura y la tabla «Requisito → dónde está») → pestaña *Tags/Releases* (se ven `v0.1.0` … `v1.0.1`) → carpeta `docs/adr` → pestaña *Actions* con el CI en verde.

**Textos en pantalla:**
- «Versionamiento: Git + Conventional Commits + SemVer»
- «Tags v0.1.0 → v1.0.1 · Release publicado»
- «14 decisiones de arquitectura documentadas (ADR)»
- «CI en GitHub Actions: pruebas, análisis estático, e2e, Docker»

**Narración:**
> Todo está en un solo repositorio: backend, frontend, base de datos y documentación. Uso Conventional Commits y versionado semántico: cada hito está etiquetado, desde la versión 0.1.0 hasta la 1.0.1, y el último tag generó un release con las imágenes publicadas.
> El README tiene una tabla que liga cada requisito de la prueba con el código que lo implementa y la prueba que lo verifica. Las decisiones importantes están en catorce ADRs. Y en Actions se ve el pipeline completo en verde: pruebas, análisis estático, pruebas end-to-end y construcción de las imágenes con escaneo de vulnerabilidades.

---

## Escena 2 · Arranque con un comando (≈ 0:50)

**Acción:** terminal: `docker compose up --build` (muestra el comando; **corta la espera** al editar) → `docker compose ps` con los tres servicios `healthy` → abre Swagger.

**Textos en pantalla:**
- «cp .env.example .env && docker compose up --build»
- «Base de datos · API · Web: los tres saludables»
- «Contrato OpenAPI / Swagger: localhost:8080/swagger-ui.html»

**Narración:**
> Para levantar todo basta copiar el archivo de ejemplo de variables y ejecutar docker compose up. Se construyen las imágenes, se crea la base de datos con sus migraciones y se cargan datos de demostración. Cuando los tres contenedores están saludables, la aplicación web queda en el puerto 4200 y el API, con su documentación Swagger, en el 8080.

---

## Escena 3 · Inicio de sesión y roles (≈ 0:50)

**Acción:** ventana A: login como `luis@demo.local` → se ve el menú reducido (Productos, Mis pedidos, Pedido aleatorio). Ventana B: login como `admin@demo.local` → menú completo (Inventario, Reportes, Usuarios, Auditoría, Promociones). Opcional: en *Usuarios*, mostrar la lista.

**Textos en pantalla:**
- «Dos roles: CLIENTE y ADMINISTRADOR»
- «Autenticación JWT · contraseñas con BCrypt»
- «El cliente no ve Inventario, Reportes, Usuarios ni Auditoría»

**Narración:**
> Hay dos roles. Aquí entro como Luis, un cliente: solo ve el catálogo, sus pedidos y el pedido aleatorio. Y aquí entro como administrador, que además gestiona inventario, reportes, usuarios, auditoría y la promoción. La autenticación usa tokens JWT y las contraseñas se guardan con BCrypt. Los permisos no solo se ocultan en la interfaz: el servidor los valida en cada petición.

---

## Escena 4 · Catálogo, búsqueda e inventario (≈ 1:15)

**Acción (admin):** *Productos* → buscar `mouse`, luego combinar categoría + precio máximo → *Nuevo producto* (SKU, nombre, precio, stock inicial) → guardar → *Inventario* → activar «Solo stock bajo» (salen `COF-001` y `DSK-001`) → **Ajustar** un producto (+5, motivo) → icono de historial (kardex).

**Textos en pantalla:**
- «Búsqueda multicriterio: texto + categoría + rango de precio»
- «CRUD de productos (baja lógica, edición con control de versión)»
- «Inventario: ajustes y kardex de cada movimiento»

**Narración:**
> El catálogo se puede buscar combinando texto, categoría y rango de precio, con orden y paginación. Como administrador creo un producto con su stock inicial. En inventario veo las existencias y puedo filtrar solo las de stock bajo. Si ajusto el stock, queda registrado en el kardex, con la cantidad resultante y el motivo. Los productos no se borran: se desactivan, para no perder el historial de pedidos.

---

## Escena 5 · Pedidos y descuentos (≈ 3:00) — la escena central

Haz los casos **en este orden**: así solo hay que mover la promoción una vez. Mouse = $ 24,50.

Antes de empezar, muestra el banner: «Promoción vigente: 10 % (50 % en pedido aleatorio, +5 % clientes frecuentes) hasta …».

### 5.1 Pedido normal — Luis, 10 %
**Acción (Luis):** *Productos* → fila `MOU-001` → **Agregar** → **Ver mi pedido**. Señala el cotizador antes de confirmar → **Confirmar pedido**.
**Cotizador:** Subtotal 24,50 · Promoción vigente (10 %) − 2,45 · **Total 22,05**.
**Textos:** «Pedido normal dentro del rango → 10 %» · «El total se calcula en el servidor, no en el navegador»
**Narración:**
> Empiezo con un pedido normal de Luis, un cliente nuevo. Antes de confirmar, el cotizador me muestra el desglose: veinticuatro con cincuenta de subtotal, diez por ciento de descuento por la promoción vigente, dos con cuarenta y cinco, y un total de veintidós con cinco. Ese cálculo lo hace el servidor; la pantalla solo lo muestra.

### 5.2 Pedido aleatorio — Luis, 50 %
**Acción (Luis):** *Pedido aleatorio* → elegir **2** productos → **Generar pedido aleatorio**. En el detalle se ve «Pedido aleatorio (50 %)» y **no** el 10 %.
**Textos:** «Pedido aleatorio: el servidor elige los productos» · «50 % REEMPLAZA al 10 % (no se acumulan)»
**Narración:**
> Ahora un pedido aleatorio. Yo solo elijo cuántos productos; el servidor escoge cuáles. Como se registra dentro del rango de la promoción, recibe cincuenta por ciento de descuento. Fíjense que reemplaza al diez por ciento: no se suman. Esa fue una decisión que documenté, porque el enunciado no lo aclaraba.

### 5.3 Cliente frecuente — Ana, 15 %
**Acción (Ana, otra ventana):** misma compra de `MOU-001`. En el cotizador: Subtotal 24,50 · Promoción vigente (10 %) − 2,45 · **Cliente frecuente (5 %) − 1,23** · **Total 20,82**. Confirmar.
**Textos:** «Cliente frecuente: ≥ 3 pedidos en 90 días» · «10 % + 5 % = 15 %»
**Narración:**
> Ana ya tiene seis pedidos en los últimos noventa días, así que es cliente frecuente. La misma compra le sale con el diez por ciento más cinco puntos adicionales: quince por ciento en total, veinte con ochenta y dos. El bono de cliente frecuente se suma, no reemplaza.

### 5.4 Aleatorio + frecuente — Ana, 55 %
**Acción (Ana):** *Pedido aleatorio* → 2 productos → generar. En el detalle: «Pedido aleatorio (50 %)» + «Cliente frecuente (5 %)».
**Textos:** «Aleatorio + frecuente = 55 %»
**Narración:**
> Y si Ana hace un pedido aleatorio, obtiene el cincuenta por ciento más los cinco puntos de cliente frecuente: cincuenta y cinco por ciento.

### 5.5 Stock insuficiente
**Acción (Luis):** agregar **3** unidades de `COF-001` (stock 2) → **Confirmar pedido**. Aparece «No hay stock suficiente para completar la operación». Después (admin) *Inventario*: `COF-001` sigue con 2 y no hay movimiento nuevo.
**Textos:** «Sin stock suficiente: la orden NO se crea y el stock NO cambia» · «UPDATE atómico en PostgreSQL: sin sobreventa»
**Narración:**
> Si pido más unidades de las que hay, el sistema rechaza el pedido completo. El stock no cambia y no queda ninguna orden a medias. Esto lo garantiza la base de datos con una actualización atómica, y lo probé con cincuenta compradores simultáneos disputándose diez unidades: exactamente diez ganan y ninguno compra de más.

### 5.6 Fuera del rango — 0 %
**Acción (admin):** *Promociones* → lápiz → cambiar **Fin** a ayer → Guardar (el estado deja de decir «Vigente ahora»). Luego: Luis compra `MOU-001` → cotizador **sin** descuento, total 24,50, banner «Sin promoción vigente». Ana hace un **pedido aleatorio** → también **0 %** (solo aparece la etiqueta «Aleatorio»).
**Textos:** «Rango de fechas parametrizable por el administrador» · «Fuera del rango: sin descuento, ni siquiera el aleatorio»
**Narración:**
> Por último, el rango de fechas es un parámetro. Como administrador muevo el fin de la promoción al pasado. Ahora Luis compra lo mismo y no hay ningún descuento, y el pedido aleatorio de Ana tampoco: el cincuenta por ciento solo vale si el pedido se registra dentro del rango. Si restauro la fecha, el descuento vuelve al instante.

*(Opcional, 20 s)* **Cancelar un pedido:** abre uno → **Cancelar pedido** → *Inventario* → icono de historial: el movimiento `CANCEL` devuelve el stock. **Texto:** «Cancelar repone el stock, una sola vez».

*(Para dejar los datos coherentes)* restaura la **Fin** de la promoción al valor original después de la toma.

---

## Escena 6 · Reportes (≈ 0:50)

**Acción (admin):** *Reportes* → recorrer: Top 5 productos más vendidos, Top 5 clientes frecuentes, «Productos activos y su stock». Opcional: aplicar un periodo con *Desde/Hasta*.

**Textos en pantalla:**
- «Top 5 productos más vendidos (por unidades)»
- «Top 5 clientes frecuentes (por número de pedidos)»
- «Los pedidos cancelados no cuentan»

**Narración:**
> Los tres reportes que pedía la prueba: los productos activos con su stock, los cinco más vendidos por unidades, y los cinco clientes con más pedidos. Los pedidos cancelados no cuentan, y los empates se resuelven de forma determinista, para que el ranking sea siempre el mismo.

---

## Escena 7 · Auditoría (≈ 0:50)

**Acción (admin):** *Auditoría* → filtrar **Acción = Pedido realizado** → expandir una fila (se ven los datos del pedido). Antes de la escena, haz un login con **contraseña incorrecta** en una ventana de incógnito; ahora filtra **Inicio de sesión fallido**.

**Textos en pantalla:**
- «Auditoría inmutable: quién, qué, cuándo»
- «Se guarda en la misma transacción que la operación»
- «Incluye inicios de sesión fallidos»

**Narración:**
> Cada acción relevante queda en una bitácora de auditoría: quién la hizo, cuándo, sobre qué entidad y con qué datos. Aquí veo el pedido que acabo de crear con su detalle. Los inicios de sesión fallidos también se registran. La bitácora se escribe en la misma transacción que la operación, así que si algo se revierte, la auditoría también; y la tabla es de solo inserción: un trigger de la base de datos impide modificar o borrar registros.

---

## Escena 8 · Calidad y pruebas (≈ 1:00)

**Acción:** terminal: muestra el final de `cd backend && ./mvnw verify` (**ya ejecutado antes**; muestra las líneas finales) → abre `backend/target/site/jacoco/index.html` → rápido a GitHub Actions. Si quieres, `cd frontend && npm test` (≈ 6 s).

Líneas que conviene resaltar del resultado: `Tests run: 88` (integración) · `All coverage checks have been met` · `You have 0 Checkstyle violations` · `BugInstance size is 0` · `BUILD SUCCESS`.

**Textos en pantalla:**
- «139 pruebas en el backend: 51 unitarias + 88 de integración con PostgreSQL real»
- «126 pruebas unitarias + 5 end-to-end en el frontend»
- «Cobertura ≥ 80 % (motor de descuentos ≥ 95 %) · Checkstyle · SpotBugs»
- «ArchUnit: los límites entre módulos se verifican automáticamente»

**Narración:**
> La calidad está atada a un solo comando, maven verify, que ejecuta las pruebas unitarias, las de integración contra una base PostgreSQL real, la verificación de la arquitectura, la cobertura mínima y el análisis estático. Son ciento treinta y nueve pruebas en el backend, más ciento veintiséis unitarias y cinco end-to-end en el frontend. El motor de descuentos exige más del noventa y cinco por ciento de cobertura, y hay pruebas de concurrencia con hilos reales. En GitHub todo esto corre en cada cambio.

---

## Escena 9 · Cierre (≈ 0:50)

**Acción:** abrir `docs/adr/0005-politica-de-descuentos.md` y `docs/supuestos.md` (sección de limitaciones) → volver a la pantalla de título.

**Textos en pantalla:**
- «Decisión clave: el 50 % reemplaza al 10 %; el +5 % se suma»
- «Limitación conocida: un token JWT no se revoca antes de expirar (1 h)»
- «Código, base de datos y documentación: github.com/ronaltrianat/ecommerce-challenge»

**Narración:**
> Para cerrar: las decisiones de negocio ambiguas del enunciado, como cómo se combinan los descuentos, las dejé documentadas y cambiables en una sola clase. También documenté lo que no hice y por qué: por ejemplo, un token no se puede revocar antes de que expire, y diría cómo resolverlo en producción. El código, las migraciones de la base de datos y toda la documentación están en el repositorio. Gracias por su tiempo.

---

## Lista de verificación para la edición

| Escena | Duración aprox. | Textos (nº) |
|---|---|---|
| 0 Apertura | 0:20 | 3 |
| 1 Repositorio | 1:00 | 4 |
| 2 Arranque | 0:50 | 3 |
| 3 Login y roles | 0:50 | 3 |
| 4 Catálogo e inventario | 1:15 | 3 |
| 5 Pedidos y descuentos | 3:00 | 12 |
| 6 Reportes | 0:50 | 3 |
| 7 Auditoría | 0:50 | 3 |
| 8 Calidad | 1:00 | 4 |
| 9 Cierre | 0:50 | 3 |
| **Total** | **≈ 10:45** | |

Si el video queda por encima de 10–11 minutos, recorta primero: la espera del `docker compose up`, la escritura de formularios y la parte opcional de cancelar un pedido.

**Antes de entregar:** reproduce el video completo una vez, comprueba que se oye bien la voz y que se leen los textos, súbelo como «No listado» y prueba el enlace en una ventana de incógnito.
