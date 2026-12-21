# LudoKey

> **Autor:** Pablo Lozano · **Módulo:** DAIA · Curso 2026/27
> **Estado:** Proyecto Integral III – Pruebas y detección de errores

Aplicación de escritorio en Java para gestionar y distribuir **licencias digitales de videojuegos** con dos modalidades:

- **Compra definitiva:** el cliente recibe una clave para siempre.
- **Alquiler por semanas:** clave con fecha de caducidad. Si no se renueva, el acceso se suspende, hay **3 días de cortesía** con recargo de **1,50 €/día** y después la licencia se revoca.

Incluye tienda con buscador semántico por IA (Google Gemini), panel **"Mi Biblioteca"** con semáforo de vencimientos, **cola de reservas FIFO** cuando un juego se agota, puntos de fidelidad y panel de administración.

---

## Tecnologías

| Elemento | Tecnología |
|---|---|
| Lenguaje | Java 21 (probado también con JDK 25) |
| Interfaz | JavaFX 21 + FXML + CSS |
| Base de datos | MySQL 8.x (si no está arrancado → H2 embebido en modo MySQL, carpeta `data/`) |
| Acceso a datos | JDBC directo + pool HikariCP, transacciones explícitas `commit/rollback` |
| Seguridad | BCrypt (jBCrypt) con salt |
| IA | API REST de Google Gemini (modelo `gemini-3.5-flash-lite`, configurable en `.env`) con `java.net.http.HttpClient` asíncrono, *timeout* de 4 s |
| Construcción | Maven |
| Pruebas y calidad | JUnit 5 · Mockito 5 · JaCoCo (cobertura) · SpotBugs + FindSecBugs (análisis estático) |
| Entorno | Visual Studio Code / Antigravity IDE |

## Arquitectura (capas)

```
Presentación   controller/ + ui/ + resources/views (FXML) + css
      │
Negocio        service/ (reglas RN-01…RN-07, IA) + dto/
      │
Acceso a datos dao/ (interfaces) + dao/jdbc/ (SQL)
      │
Persistencia   persistence/ (pool, transacciones, creación del esquema) → MySQL / H2
```

## Cómo ejecutarlo

**Requisitos:** JDK 21 o superior y Maven 3.9 o superior (con `JAVA_HOME` apuntando al JDK y `mvn` en el `PATH`). MySQL es **opcional**.

1. *(Opcional)* Copia `.env.example` como `.env` y rellena tus datos de MySQL y tu `GEMINI_API_KEY`.
   - Sin MySQL → la app crea sola una base de datos H2 en `data/`.
   - Sin clave de Gemini → la app funciona igual: la ficha se rellena a mano y la búsqueda usa filtros (CL-04).
2. Arranca la aplicación con una de estas opciones:
   - Doble clic en `ejecutar.bat` o, en la terminal, `.\ejecutar.bat`.
   - `mvn javafx:run`.
   - En VS Code / Antigravity IDE (con el *Extension Pack for Java*): pulsa **F5** o el botón ▶ de la barra superior; el perfil «LudoKey» de `.vscode/launch.json` arranca `Launcher.java`.
3. Para lanzar las pruebas: `mvn test` (ver [Pruebas automatizadas](#pruebas-automatizadas-entrega-3)).

### Entrar en la aplicación: perfiles guardados

Al crear una base de datos nueva se crean estas cuentas, **sin ninguna contraseña escrita en el código** (corrección de la auditoría de seguridad, SEC-01):

| Usuario | Rol | Se crea… |
|---|---|---|
| `admin` | Administrador | siempre |
| `pablo` | Cliente con 120 puntos (puede probar el canje) | si `LUDOKEY_DEMO=true` (por defecto) |
| `jugador1` | Cliente | si `LUDOKEY_DEMO=true` |
| `cliente_moroso` | Cliente sancionado (no puede alquilar) | si `LUDOKEY_DEMO=true` |

- En la pantalla de login aparecen los **perfiles guardados en este equipo**: **«Continuar como admin»** y **«Continuar como pablo»**. Funcionan como los perfiles guardados de una red social: entras con un clic sin escribir la contraseña. El botón ✕ olvida el perfil.
- Las contraseñas salen de `ADMIN_PASSWORD` y `DEMO_PASSWORD` del `.env`. Si no las defines, se generan aleatorias (fuertes y que no se muestran), y solo se entra con los perfiles guardados.
- Al iniciar sesión con contraseña puedes marcar **«Recordar este perfil en este equipo»** para añadir tu cuenta a la lista.
- Los perfiles se guardan en `data/perfiles-guardados.properties`. Ese fichero no se sube a Git y la base de datos solo guarda el hash SHA-256 de cada token.

Las cuentas nuevas que se registren deben usar una **contraseña fuerte**: entre 8 y 64 caracteres, con mayúscula, minúscula, número y símbolo.

> Para empezar de cero, cierra la app y borra la carpeta `data/`. Si tu carpeta `data/` es de una versión anterior, la cuenta `admin` sigue teniendo la contraseña antigua (la app lo avisa en el log): bórrala para que se cree con el nuevo sistema.

---

## Pruebas automatizadas (entrega 3)

Las pruebas usan una base de datos **H2 en memoria** (`DB_URL` en el `pom.xml`). Nunca tocan tu MySQL ni la carpeta `data/`.

| Qué | Comando | Resultado |
|---|---|---|
| Ejecutar todas las pruebas (199) | `mvn test` | Informe de cobertura JaCoCo en `target/site/jacoco/index.html` |
| Una sola clase de prueba | `mvn test -Dtest=TiendaServiceTest` | |
| Análisis estático (SpotBugs + FindSecBugs) | `mvn compile spotbugs:check` | Falla si hay avisos sin justificar. Informe en `target/reports/spotbugs.html` |
| Ver los avisos en la interfaz de SpotBugs | `mvn compile spotbugs:gui` | |

> Si `mvn` no está en el `PATH`, IntelliJ IDEA incluye uno en `plugins/maven-plugin/lib/maven3/bin/mvn`.

**Sin terminal (VS Code / Antigravity):**

- Todas las pruebas: vista *Testing* (icono del matraz) → *Run Tests*.
- Una clase o una sola prueba: el círculo del margen junto a la línea de la clase o del método.
- `.vscode/settings.json` da a estas ejecuciones la misma configuración que el `pom.xml` (H2 en memoria), así que tampoco tocan datos reales.
- El informe de JaCoCo solo lo genera Maven: panel *Maven* → *Lifecycle* → *test*.
- Ni el ▷ de arriba a la derecha ni F5 lanzan las pruebas: arrancan la aplicación.

Organización de las pruebas (`src/test/java`):

| Tipo | Clases |
|---|---|
| Unitarias (JUnit 5, sin BBDD) | `CalculadoraImportesTest`, `AlquilerDetalleTest`, `PasswordPolicyTest`, `PasswordTest`, `SeguridadCorreccionesTest`, `FormatosTest`, `ComponentesTest`, `DatabaseConnectionTest`, `GeminiClientTest` |
| Unitarias con Mockito (DAO, conexión y Gemini simulados) | `AuthServiceTest`, `TiendaServiceTest`, `VencimientoServiceTest`, `IaServiceTest`, `AdminServiceTest` (la utilidad `TransaccionesSimuladas` simula `TransactionManager` con `mockStatic`) |
| Integración (servicios + DAO + SQL real sobre H2) | `ReglasNegocioIntegracionTest`, `BusquedaCatalogoIntegracionTest` |

La documentación completa de la entrega 3 está en [`docs/entrega3/`](docs/entrega3/README.md):

- [Estrategia y casos de prueba](docs/entrega3/01-estrategia-de-pruebas.md)
- [Pruebas automatizadas y cobertura](docs/entrega3/02-pruebas-y-cobertura.md)
- [Calidad y depuración](docs/entrega3/03-calidad-y-depuracion.md)
- [Auditoría de seguridad](docs/entrega3/04-auditoria-de-seguridad.md)
- [Registro de uso de IA](docs/entrega3/05-registro-uso-ia.md)
