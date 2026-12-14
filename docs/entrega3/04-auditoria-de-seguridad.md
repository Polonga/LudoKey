# 4. Auditoría de seguridad con un agente de IA (Bloque 4)

## 4.1 Preparación

**Agente:** un subagente de Claude Code (modelo Claude Opus 5.5), lanzado desde el IDE Antigravity en modo **solo lectura**.

**Material entregado:** una **copia** del repositorio en una carpeta temporal, para que, aunque el agente intentara escribir, el código real no pudiera cambiar. La copia **no contenía** `.env`, la carpeta `data/` ni ninguna clave API, contraseña real o dato personal, tal como exige el enunciado.

**Prompt utilizado** (resumido; el original incluía la lista completa de componentes):

> Actúa como auditor de seguridad de aplicaciones Java. Debes realizar una AUDITORÍA DE SEGURIDAD **SIN MODIFICAR NINGÚN ARCHIVO**: no edites, no crees ni borres ficheros, no ejecutes compilaciones ni comandos que cambien nada. Solo lee código.
>
> **Contexto de la aplicación**
> - **Finalidad:** aplicación de escritorio para vender y alquilar por semanas licencias digitales de videojuegos, con cola de reservas FIFO, puntos de fidelidad, recargo por retraso, cortesía de 3 días y revocación y sanción.
> - **Arquitectura:** Java 21, JavaFX + FXML (`controller/`, `ui/`), servicios en `service/`, DAO JDBC en `dao/jdbc/`, HikariCP, transacciones explícitas, cliente REST de Google Gemini y configuración en `.env`.
> - **Persistencia:** MySQL 8 con respaldo a H2 embebido en `./data`. Contraseñas con BCrypt.
> - **Usuarios y permisos:** CLIENTE (solo debe actuar sobre sus propios alquileres) y ADMIN. La sesión se guarda en memoria en `SessionContext`.
>
> **Aspectos a revisar como mínimo:** validación de datos, inyecciones (SQL y *prompts*), autenticación y autorización, secretos y credenciales, manejo de errores, dependencias y configuración. Si algún aspecto no aplica, justifícalo.
>
> **Formato para cada hallazgo:** ID, Problema, Ubicación, **Evidencia** (fragmento literal del código, obligatorio: *si no puedes aportar evidencia concreta, no lo incluyas como hallazgo*), Gravedad, Consecuencia, Solución, Verificación y Confianza.
>
> Al final, añade una sección "Aspectos revisados sin hallazgos" con su evidencia. **No inventes problemas: si algo es correcto, dilo.**

Decisiones del prompt:

- Se dio contexto de negocio (roles, qué es un dato sensible aquí) para que la IA pudiera valorar la gravedad.
- Se exigió una evidencia literal en cada hallazgo para reducir las invenciones.
- Se pidió una confianza por hallazgo para saber dónde mirar con más cuidado.
- Se pidieron también los aspectos **correctos**, para comprobar que la IA había leído de verdad el código y no solo listaba riesgos genéricos.

## 4.2 Resultado del agente

El agente devolvió **12 hallazgos** y una lista de aspectos revisados sin problemas.

| ID | Hallazgo | Gravedad (IA) | Confianza (IA) | Revisión propia | Decisión |
|---|---|---|---|---|---|
| SEC-01 | Cuenta `admin/admin` precargada y botones de autorrelleno en el login | Crítica | Alta | ✅ Confirmado | **Corregido** |
| SEC-02 | Servicios de cliente sin comprobar que el `clienteId` es el de la sesión (IDOR) | Media | Alta | ✅ Confirmado | **Corregido** |
| SEC-03 | MySQL sin TLS, con `allowPublicKeyRetrieval` y usuario `root` | Media | Alta | ✅ Confirmado | **Corregido** (TLS y URL); `root` documentado |
| SEC-04 | Autorización solo en el cliente y credenciales de BBDD en cada puesto | Media | Media | ✅ Confirmado (arquitectura) | Aceptado y documentado |
| SEC-05 | H2 de respaldo sin contraseña ni cifrado; claves de activación en claro | Media | Alta | ✅ Confirmado | Aceptado y documentado |
| SEC-06 | Login sin límite de intentos; enumeración de usuarios por tiempo de respuesta | Baja | Alta | ✅ Confirmado | **Corregido en parte** (tiempo constante) |
| SEC-07 | Excepciones no controladas; detalles internos en los diálogos | Baja | Alta | ✅ Confirmado | **Corregido en parte** |
| SEC-08 | Validación incompleta en la capa de servicio | Baja | Alta | ✅ Confirmado | **Corregido** |
| SEC-09 | Inyección de *prompts* y sin límites en las consultas a Gemini | Baja | Media | ⚠️ Confirmado, impacto menor | **Corregido** (longitud y limpieza) |
| SEC-10 | Configuración no validada (parámetros JDBC, endpoint de IA sin HTTPS, `.env`) | Baja | Media | ⚠️ Confirmado en parte | **Corregido en parte** |
| SEC-11 | Condiciones de carrera en RN-01, RN-06 y reservas | Baja | Media | ⚠️ Confirmado solo con varios puestos | Aceptado y documentado |
| SEC-12 | Sin análisis automático de dependencias; jBCrypt sin mantenimiento | Baja | Media | ✅ Confirmado (no hay CVE aplicables) | Aceptado (recomendación) |

**8 de 12 hallazgos corregidos** (5 por completo y 3 en parte). Los otros 4 dependen de la arquitectura o del despliegue y se aceptan de forma justificada.

### Aspectos revisados

La auditoría cubrió los seis ámbitos que pide el enunciado. Para cada uno, esto es lo que se comprobó, lo que está bien hecho (con su evidencia) y los hallazgos que salieron:

| Ámbito | Qué se comprobó | Lo que está bien (evidencia) | Hallazgos |
|---|---|---|---|
| Validación de datos | Entradas vacías, formatos incorrectos, valores fuera de rango y datos manipulados | El registro valida el usuario (`^[A-Za-z0-9_.-]{3,30}$`), el correo (≤ 100), el teléfono y la contraseña. Los precios van de 0,01 a 9 999,99 €, el PEGI se limita a la lista oficial, las semanas de 1 a 2 y los códigos a `^[A-Z0-9][A-Z0-9-]{4,49}$`. Los lotes son todo o nada. La BBDD tiene `CHECK` y `UNIQUE`. | SEC-08 (corregido), SEC-11 (aceptado) |
| Inyecciones | Construcción de las consultas SQL y tratamiento de datos externos (respuestas de la IA, *prompts*) | Todo el SQL usa `PreparedStatement` con parámetros `?`. Solo se concatenan fragmentos constantes (`" AND v.genero = ?"`). La respuesta de la IA se lee con Gson como `JsonObject` y solo se aceptan ids del catálogo. Se muestra en `Label` de JavaFX, que no interpreta HTML. | SEC-09 (corregido). **Sin inyección SQL.** |
| Autenticación y autorización | Identidad y permisos en cada operación | Contraseñas con BCrypt (coste 12, *salt* aleatorio). El mensaje de error del login es el mismo para usuario o contraseña. Todos los métodos de `AdminService` exigen rol de administrador, y `ViewNavigator` comprueba el rol antes de abrir cada vista. | SEC-01, SEC-02 y SEC-06 (corregidos), SEC-04 (aceptado) |
| Secretos y credenciales | Contraseñas, claves API, tokens y credenciales en el código, la configuración o el repositorio | No hay claves API ni contraseñas reales en el repositorio: se buscaron `AIza`, `api_key=`, `password=`, `secret` y `token`. `.env` y `data/` están en `.gitignore`. La clave de Gemini va en una cabecera, no en la URL, y nunca se escribe en el log. | SEC-01 y SEC-03 (corregidos), SEC-05 (aceptado) |
| Manejo de errores | Exposición de información interna o sensible | Los logs no registran contraseñas ni la clave API. La URL de MySQL se registra sin contraseña. | SEC-07 (corregido en parte) |
| Dependencias y configuración | Versiones de las bibliotecas y configuraciones inseguras | Se revisaron las CVE conocidas de MySQL Connector 8.3.0, H2 2.2.224, Gson 2.10.1, jBCrypt 0.4, HikariCP, SLF4J y dotenv: **ninguna afecta a las versiones usadas**. | SEC-03 y SEC-10 (corregidos), SEC-12 (aceptado) |

**No aplica**, por ser una aplicación de escritorio JavaFX sin servidor web: CSRF, cookies y tokens de sesión web, CORS, cabeceras HTTP y XSS en HTML. Tampoco hay deserialización de objetos Java, ejecución de comandos del sistema, `WebView` ni subida de ficheros. La pasarela de pago es simulada y no procesa datos de tarjetas.

## 4.3 Revisión de los hallazgos

La evidencia de cada hallazgo se comprobó en el código original antes de decidir nada. A continuación, cada hallazgo con los 7 campos del enunciado y la decisión tomada.

### SEC-01 · Credenciales de administrador por defecto y botones de autorrelleno — Crítica

- **Problema:** al crear cualquier base de datos vacía (también la MySQL de producción) se insertaban `admin/admin` y clientes con contraseñas triviales. El login tenía botones "modo depuración" que rellenaban las credenciales del administrador.
- **Ubicación:** `persistence/SchemaInitializer.java` (l. 130-141), `controller/LoginController.java` (l. 107-118), `views/login-view.fxml` (l. 40-49) y `README.md`.
- **Evidencia:**
  ```java
  ps.setString(1, "admin");
  ps.setString(2, PasswordUtil.hash("admin"));
  …
  private void fillAdmin() { txtLoginUser.setText("admin"); txtLoginPass.setText("admin"); }
  ```
- **Gravedad:** Crítica. **Revisión:** confirmado; es el hallazgo más grave.
- **Consecuencia:** cualquiera que abriera la aplicación era administrador con un clic: veía los datos personales de todos los clientes y todas las claves de activación, cambiaba precios y levantaba sanciones.
- **Solución aplicada:** el autor quería mantener la comodidad de entrar con un clic. Por eso, en vez de eliminar los botones, se sustituyeron por **perfiles guardados** al estilo de las cuentas recordadas de las redes sociales:
  - No hay contraseñas en el código. La del administrador sale de `ADMIN_PASSWORD` si cumple la política; si no, se genera una **aleatoria** de 20 caracteres con `SecureRandom` que no se muestra en ningún sitio.
  - Los clientes de demostración solo se crean con `LUDOKEY_DEMO=true`.
  - El login muestra "Continuar como *usuario*", que funciona con un **token aleatorio de 256 bits** guardado en el equipo (`data/perfiles-guardados.properties`). En la BBDD (tabla `perfiles_guardados`) solo se guarda su **hash SHA-256**, igual que con las contraseñas.
  - Al entrar con contraseña se puede marcar "Recordar en este equipo". Cada perfil tiene un botón ✕ para olvidarlo, que revoca el token en la BBDD.
  - Un token desconocido, de otro usuario o con el rol manipulado se rechaza y se borra del equipo.
  - El arranque avisa en el log si el administrador sigue con la contraseña `admin` (bases de datos antiguas).

  ![Login con perfiles guardados](img/login-perfiles.png)
- **Verificación:**
  - `ReglasNegocioIntegracionTest.lasContrasenasAntiguasPorDefectoYaNoFuncionan`: `admin/admin` y `pablo/pablo123` ya no entran.
  - `…losPerfilesIniciales_permitenEntrarConUnClicSinConocerLaContrasena`, `…unPerfilRecordadoSePuedeOlvidarYSuTokenDejaDeServir` y `…unTokenManipuladoNoAbreSesion`.
  - `AuthServiceTest.recordarPerfilGuardaSoloElHashEnLaBaseDeDatos` (con `ArgumentCaptor`), `tokenDeOtroUsuarioNoSirve` y `tokenDesconocidoSeOlvida`.
  - `SeguridadCorreccionesTest.contrasenaAleatoriaCumpleLaPolitica` (×20), `tokensAleatoriosDe256Bits` y `perfilManipuladoSeIgnora`.
  - Prueba manual: con "Continuar como pablo" se abre la tienda con su sesión y sus 120 puntos.

### SEC-02 · Los servicios de cliente aceptan cualquier `clienteId` (IDOR) — Media

- **Problema:** `TiendaService` y `BibliotecaService` recibían el `clienteId` por parámetro y nunca lo comparaban con el de la sesión.
- **Ubicación:** `service/TiendaService.java` (l. 91, 123, 153 y 198) y `service/BibliotecaService.java` (l. 73-96, 113, 122, 160, 170 y 235-238).
- **Evidencia:**
  ```java
  public OperationResult<Transaccion> comprar(int clienteId, int videojuegoId, boolean canjearPuntos) {
      return ejecutar(() -> enTransaccion(conn -> {
          Cliente cliente = cargarCliente(conn, clienteId);
  ```
  El propio agente señaló que una prueba de integración existente compraba con el id de un cliente distinto al de la sesión, y la operación se completaba.
- **Gravedad:** Media. **Revisión:** confirmado. Desde la interfaz actual no se puede explotar, porque los controladores pasan el id de la sesión, pero la regla "cada cliente solo actúa sobre lo suyo" dependía únicamente de la capa de presentación.
- **Consecuencia:** un controlador nuevo o un error de programación permitiría comprar a cargo de otro cliente, gastar sus puntos o leer sus claves de activación.
- **Solución aplicada:** nuevo `SessionContext.exigirCliente(clienteId)`, que lanza `AccesoDenegadoException` si no hay sesión de cliente o si el id no coincide. Se llama en **todos** los métodos públicos de cliente: contexto, compra, alquiler, reserva, biblioteca, historial, reservas, prórroga y reactivación. Se dejó el parámetro en las firmas para no reescribir los controladores, pero ya no se puede usar para suplantar a nadie.
- **Verificación:**
  - `SeguridadCorreccionesTest.exigirClienteCompruebaElId`.
  - `TiendaServiceTest.noSePuedeComprarEnNombreDeOtroCliente` (además, con `verifyNoInteractions` se comprueba que no se llega a la BBDD) y `sinSesionNoHayOperacionesDeCliente`.
  - `ReglasNegocioIntegracionTest.unClienteConSesionNoPuedeComprarNiVerLaBibliotecaDeOtro` y `unClienteNoPuedeTocarElAlquilerDeOtro`.
  - El mutante M4 (quitar la comprobación del id) hace fallar 3 de estas pruebas.

### SEC-03 · Conexión a MySQL sin TLS, con `allowPublicKeyRetrieval` y `root` — Media

- **Problema:** la URL desactivaba TLS y permitía obtener la clave RSA del servidor sin verificarla. Además, se usaba `root` por defecto.
- **Ubicación:** `persistence/DatabaseConnection.java` (l. 63-69) y `.env.example` (l. 5-9).
- **Evidencia:**
  ```java
  "jdbc:mysql://%s:%s/%s?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Europe/Madrid"
  ```
- **Gravedad:** Media si MySQL está en otra máquina; Baja si es `localhost`. **Revisión:** confirmado.
- **Consecuencia:** se podrían capturar en la red las claves de activación, los datos personales y las credenciales. Un atacante intermedio podría suplantar al servidor.
- **Solución aplicada:** la URL se construye en `DatabaseConnection.urlMySql(...)`, que se puede probar aparte:
  - Sin `useSSL=false`: el modo TLS sale de `DB_SSL_MODE`, por defecto `PREFERRED`, y admite `REQUIRED` o `VERIFY_IDENTITY` para servidores remotos.
  - `allowPublicKeyRetrieval` solo si se pide expresamente (`DB_ALLOW_PUBLIC_KEY_RETRIEVAL=true`).
  - Se validan host, puerto (1-65535), nombre de la BBDD (`^[A-Za-z0-9_]{1,64}$`) y modo TLS, lo que también corrige parte de SEC-10.
- **Lo que no se cambió, y por qué:**
  - `VERIFY_IDENTITY` no es el valor por defecto: exige certificados y rompería la instalación local habitual de un alumno. Se documenta en `.env.example` como recomendado para servidores remotos.
  - El usuario `root` sigue en la plantilla porque es el de una instalación local de MySQL. Se añadió un comentario que recomienda un usuario propio con permisos solo sobre `gamestore_db`.
- **Verificación:** `DatabaseConnectionTest.urlPorDefectoSinOpcionesInseguras`, `modoEstrictoParaServidorRemoto`, `parametrosManipuladosSeRechazan` (p. ej. `DB_NAME="x?autoDeserialize=true"`) y `puertoEnLosLimites`.

### SEC-04 · La autorización solo existe en el cliente de escritorio — Media

- **Problema:** cada puesto tiene las credenciales de la BBDD en su `.env`, y los controles de rol se aplican en el proceso de la aplicación.
- **Ubicación:** `persistence/DatabaseConnection.java` (l. 69), `security/SessionContext.java` (l. 12-13) y `config/AppConfig.java`.
- **Evidencia:** `private static Cliente clienteActual;` y `crearPool(url, AppConfig.get("DB_USER", "root"), …)`.
- **Gravedad:** Media. **Revisión:** confirmado, pero es una **limitación de la arquitectura** de dos capas que pide el proyecto (JavaFX + JDBC), no un error de implementación.
- **Consecuencia:** quien tenga el `.env` de un puesto puede modificar la BBDD directamente, saltándose las reglas.
- **Decisión: aceptado y documentado.** La solución real (un backend con una API REST) está fuera del alcance de la asignatura. La aplicación está pensada para puestos controlados de la tienda, no para instalarse en los equipos de los clientes.
- **Verificación:** no aplica en esta entrega. Se deja como mejora futura.

### SEC-05 · H2 de respaldo sin contraseña ni cifrado; claves en claro — Media

- **Problema:** si MySQL no responde se abre `./data/gamestore_h2` con el usuario `sa` sin contraseña y sin cifrado. Las claves de activación se guardan en texto claro.
- **Ubicación:** `persistence/DatabaseConnection.java` (l. 26-27 y 52-57) y `sql/schema.sql` (l. 47).
- **Evidencia:** `crearPool(H2_URL_LOCAL, "sa", "", "H2-Local-Pool");` y `codigo_activacion VARCHAR(50) NOT NULL UNIQUE`.
- **Gravedad:** Media. **Revisión:** confirmado.
- **Consecuencia:** una copia de la carpeta `data/` expone las claves y los datos de los clientes.
- **Decisión: aceptado y documentado.** El respaldo a H2 es un requisito de las entregas anteriores para poder usar la aplicación sin MySQL. Cifrar las claves obliga a gestionar una clave maestra fuera de la BBDD, que en una aplicación de escritorio acabaría también en el equipo. `data/` está en `.gitignore` y se recomienda MySQL para un uso real. Una mejora futura sería `CIPHER=AES` con una contraseña de configuración.
- **Verificación:** no aplica en esta entrega.

### SEC-06 · Login sin límite de intentos y enumeración por tiempo de respuesta — Baja

- **Problema:** BCrypt (unos 0,2 s) solo se ejecutaba si el usuario existía, así que el tiempo de respuesta revelaba qué usuarios existen. Tampoco había límite de intentos.
- **Ubicación:** `service/AuthService.java` (l. 52-64).
- **Evidencia:**
  ```java
  if (cliente.isPresent() && PasswordUtil.coincide(password, cliente.get().getPasswordHash())) {
  ```
- **Gravedad:** Baja. **Revisión:** confirmado.
- **Consecuencia:** se podrían descubrir nombres de usuario válidos y probar contraseñas por fuerza bruta.
- **Solución aplicada:** si el usuario no existe se ejecuta `PasswordUtil.comprobacionFicticia(password)`, una verificación BCrypt contra un hash ficticio con el mismo coste, para que el tiempo sea el mismo. El mensaje de error ya era único.
- **No aplicado:** el bloqueo tras N intentos. Exige una tabla de intentos y una política de desbloqueo (¿quién desbloquea a un administrador bloqueado?). En una aplicación de escritorio, donde el atacante tiene que estar delante del equipo, se considera de baja prioridad.
- **Verificación:** `SeguridadCorreccionesTest.comprobacionFicticiaSiempreFalla` y `AuthServiceTest.loginNoPermiteEnumerarUsuarios` (mismo mensaje). Que el tiempo sea igual no se comprueba con una prueba automática porque sería inestable; se comprobó leyendo el código.

### SEC-07 · Excepciones no controladas y detalles internos en los diálogos — Baja

- **Problema:** `ServicioBase.ejecutar` solo capturaba las excepciones de negocio y de BBDD. Al arrancar, el diálogo de error mostraba `e.getMessage()` con detalles técnicos.
- **Ubicación:** `service/ServicioBase.java` (l. 27-36), `BibliotecaService.java` (l. 137 y 185) y `App.java` (l. 37-40).
- **Evidencia:**
  ```java
  Cliente cliente = clienteDAO.findById(conn, clienteId).orElseThrow();
  Dialogos.error("No se pudo abrir la base de datos", e.getMessage());
  ```
- **Gravedad:** Baja. **Revisión:** confirmado.
- **Consecuencia:** se verían mensajes como "Access denied for user 'root'@…", nombres de tablas o rutas internas, y la interfaz quedaría a medias.
- **Solución aplicada:**
  - `catch (RuntimeException e)` en `ejecutar`: el error se registra en el log y el usuario ve un mensaje genérico.
  - `orElseThrow(() -> new BusinessException("El cliente no existe."))`.
  - El diálogo de arranque muestra un texto fijo y deja el detalle en el log.
- **No aplicado:** un `UncaughtExceptionHandler` global ni envolver todos los métodos de lectura. Las lecturas ya convierten la `SQLException` en `DataAccessException` y los controladores la tratan, y añadirlo exigiría tocar todos los controladores.
- **Verificación:** `AuthServiceTest.errorDeBaseDeDatosNoExponeDetallesInternos` (una `SQLException` con SQL en el mensaje no llega al usuario), `AuthServiceTest.errorInesperadoDaMensajeGenerico` y `TiendaServiceTest.clienteInexistente`.

### SEC-08 · Validación incompleta en la capa de servicio — Baja

- **Problema:** varias entradas solo estaban limitadas por la interfaz: sinopsis, cantidad de códigos generados, tamaño del lote, límite del listado, semanas del presupuesto y longitud de la contraseña (BCrypt ignora lo que pase de 72 bytes).
- **Ubicación:** `service/AdminService.java`, `service/BibliotecaService.java` y `security/PasswordPolicy.java`.
- **Evidencia:** `while (codigos.size() < cantidad) {` sin límite, y `if (password == null || password.length() < LONGITUD_MINIMA)` sin máximo.
- **Gravedad:** Baja. **Revisión:** confirmado.
- **Consecuencia:** consumo excesivo de memoria con cantidades enormes, errores SQL genéricos y contraseñas distintas aceptadas como iguales.
- **Solución aplicada:**
  - Sinopsis ≤ 2000 caracteres. La IA proponía 1000; se dejó más margen para descripciones escritas a mano. Las del catálogo actual no pasan de 170 caracteres y las generadas por IA se truncan a 600. Lo importante es que haya un límite en el servicio.
  - Entre 1 y 100 códigos generados, con título obligatorio.
  - Lote ≤ 500 códigos.
  - Listado acotado entre 1 y 500.
  - `validarSemanas` en los 3 presupuestos.
  - Contraseña ≤ 64 caracteres.
- **Verificación:** `AdminServiceTest.sinopsisDemasiadoLarga`, `loteDemasiadoGrande`, `cantidadDeCodigosFueraDeRango`; `TiendaServiceTest.presupuestoConSemanasFueraDeRango`; `SeguridadCorreccionesTest.longitudMaximaDeLaContrasena` (64 se acepta, 65 no).

### SEC-09 · Inyección de *prompts* y sin límites en las consultas a Gemini — Baja

- **Problema:** el texto del cliente se insertaba en el *prompt* sin límite de longitud y con saltos de línea.
- **Ubicación:** `service/IaService.java` (l. 72-88).
- **Evidencia:** `""".formatted(descripcion.trim().replace("\"", "'"), lista);`
- **Gravedad:** Baja. **Revisión:** confirmado, con un atenuante que la propia IA reconoció: la respuesta se filtra a ids existentes del catálogo, así que la IA no puede inventar juegos ni ejecutar acciones. Un cliente solo podría manipular **sus propios** resultados.
- **Consecuencia:** textos enormes agotarían la cuota de la clave API compartida.
- **Solución aplicada:** `IaService.textoSeguroParaPrompt`. Cambia `"` por `'`, convierte los caracteres de control y los saltos de línea en espacios, junta los espacios repetidos y **trunca a 200 caracteres**. Se aplica a la búsqueda y al autocompletado de fichas.
- **No aplicado:** separar las instrucciones en `systemInstruction` y limitar la frecuencia de peticiones. Dado el atenuante, el beneficio es pequeño.
- **Verificación:** `IaServiceTest.consultaLargaConSaltosDeLineaSeLimpia` (captura el *prompt* con `ArgumentCaptor`), `lasComillasDelUsuarioSeNeutralizan` y `recomendarDescartaIdsInventadosYRepetidos`.

### SEC-10 · Configuración no validada — Baja

- **Problema:**
  - `DB_HOST`, `DB_PORT` y `DB_NAME` se concatenaban en la URL sin validar.
  - `GEMINI_API_URL` podía ser `http://`, y la clave API viajaría sin cifrar.
  - `DB_URL` acepta cualquier URL JDBC.
  - El `.env` se lee del directorio de trabajo.
- **Ubicación:** `persistence/DatabaseConnection.java`, `service/ia/GeminiClient.java` y `config/AppConfig.java`.
- **Evidencia:** `.uri(URI.create(apiUrl)) … .header("x-goog-api-key", apiKey)` sin comprobar el esquema.
- **Gravedad:** Baja (requiere poder escribir el `.env` del equipo). **Revisión:** confirmado en parte.
- **Consecuencia:** desviar la conexión o la clave de la IA a un servidor ajeno.
- **Solución aplicada:**
  - Validación de host, puerto y nombre de la BBDD (ver SEC-03).
  - `GeminiClient.estaConfigurado()` exige `https`. Con `http` la IA se desactiva y la aplicación sigue con el plan B.
- **Aceptado:**
  - `DB_URL` libre: lo necesitan las pruebas y permite usar otra BBDD a propósito.
  - La ubicación del `.env`.

  Quien puede modificar ambas cosas ya tiene acceso de escritura al equipo, y entonces podría cambiar el propio programa.
- **Verificación:** `GeminiClientTest.urlSinHttpsNoSeUsa` y `DatabaseConnectionTest.parametrosManipuladosSeRechazan`.

### SEC-11 · Condiciones de carrera en RN-01, RN-06 y reservas — Baja

- **Problema:** "máximo 2 alquileres", "sin licencia duplicada" y "sin reserva duplicada" se comprueban y después se actúa, sin bloquear la fila del cliente.
- **Ubicación:** `service/TiendaService.java` (l. 162-167 y 202-210).
- **Evidencia:** `if (alquilerDetalleDAO.contarAlquileresVigentes(conn, clienteId) >= ReglasNegocio.MAX_ALQUILERES_SIMULTANEOS) {`
- **Gravedad:** Baja. **Revisión:** solo se puede dar si **la misma cuenta** se usa a la vez en dos puestos contra la misma MySQL. La asignación de claves y el canje de puntos sí son atómicos (`UPDATE … WHERE estado = ?`), que es lo que protege el dinero y las claves.
- **Decisión: aceptado y documentado.** Mejora futura: `SELECT … FOR UPDATE` sobre la fila del cliente al empezar cada operación.

### SEC-12 · Dependencias sin análisis automático — Baja

- **Problema:** no hay OWASP Dependency-Check ni similar. jBCrypt 0.4 (2015) ya no se mantiene.
- **Ubicación y evidencia:** `pom.xml`, `<artifactId>jbcrypt</artifactId><version>0.4</version>`.
- **Revisión:** el agente revisó las CVE conocidas de cada dependencia (MySQL Connector, H2, Gson, jBCrypt…) y **no encontró ninguna aplicable** a las versiones usadas. Se marcó con certeza media o baja donde no estaba seguro, y se aceptó así.
- **Decisión: aceptado como recomendación.** Añadir `dependency-check-maven` exige descargar y mantener actualizada en cada equipo la base de datos de vulnerabilidades del NVD, algo desproporcionado para esta entrega. SpotBugs + FindSecBugs sí se integró (Bloque 3).

## 4.4 Errores, omisiones y posibles falsos positivos de la IA

La IA acertó en lo importante: el hallazgo crítico (SEC-01) y el IDOR (SEC-02) eran reales, y no se encontró ningún hallazgo inventado. Todas las evidencias citadas existían en el código. Aun así, la revisión propia detectó:

1. **Dio por bueno un error.** En "aspectos revisados sin hallazgos" escribió: *"El PEGI se ajusta al valor oficial más cercano"*. Era justo el defecto **D-01** (Bloque 3): ajustar al más cercano rebaja la edad mínima. La IA leyó el código pero no cuestionó la regla de negocio.
2. **Subestimó otro.** Mencionó que los comodines `%` y `_` del `LIKE` no se escapan, pero lo descartó porque "solo afecta a la búsqueda, no a la seguridad". Desde el punto de vista de la seguridad es correcto, pero era un defecto funcional real (**D-02**).
3. **Gravedades a matizar.** SEC-04 y SEC-05 se calificaron como Media. Para el uso previsto (puestos controlados de una tienda) se consideran limitaciones de la arquitectura más que vulnerabilidades de la implementación.
4. **Algunas soluciones desproporcionadas.** Proponía un backend REST (SEC-04), `VERIFY_IDENTITY` por defecto (SEC-03) y OWASP Dependency-Check (SEC-12). Son correctas en abstracto, pero no encajan con el alcance ni con el entorno de la asignatura, así que se adaptaron o se dejaron como recomendación.

### Posibles falsos positivos

Ningún hallazgo resultó falso del todo: todas las evidencias citadas existían en el código. Pero al revisarlos, varios resultaron tener menos riesgo del que indicaba la IA, y no se trataron como vulnerabilidades:

- **SEC-04 y SEC-05:** no son errores de implementación, sino consecuencias de la arquitectura de escritorio de dos capas que pide el proyecto. Se aceptan como limitaciones documentadas.
- **SEC-11:** solo se podría dar con la **misma cuenta** usada a la vez en dos puestos. El dinero y las claves ya están protegidos por `UPDATE` condicionales y atómicos.
- **SEC-12:** la IA no encontró ninguna CVE aplicable. Es una recomendación de mantenimiento, no una vulnerabilidad.
- **SEC-09:** el riesgo era menor de lo que sugiere el nombre, porque la respuesta de la IA se filtra a ids del catálogo. Se corrigió igualmente, porque el coste era bajo.

Además, los **10 avisos de inyección SQL** de SpotBugs + FindSecBugs (apartado 3.4) son falsos positivos. La auditoría de la IA y la revisión manual, llamada por llamada, llegaron a la misma conclusión: todo el SQL está parametrizado.

## 4.5 Verificación final

Todas las correcciones de seguridad tienen al menos una prueba automática. La batería completa pasa y SpotBugs + FindSecBugs no da ningún aviso:

```
[INFO] Tests run: 199, Failures: 0, Errors: 0, Skipped: 0
[INFO] BugInstance size is 0
[INFO] BUILD SUCCESS
```

Prueba manual en la aplicación (con una BBDD H2 temporal, sin datos reales):

- El login muestra los perfiles "Continuar como admin · Administrador" y "Continuar como pablo · Cliente".
- Al entrar como pablo se abre la tienda con "Bienvenido, pablo." y 120 puntos.
- Mi Biblioteca se abre sin errores en el log.

![Tienda tras entrar con el perfil guardado](img/tienda-pablo.png)
