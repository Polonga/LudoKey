# LudoKey

> **Autor:** Pablo Lozano · **Módulo:** DAIA · Curso 2026/27
> **Estado:** Proyecto Integral II – Generación, Refactorización y Optimización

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
| Construcción | Maven · Pruebas: JUnit 5 |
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

El mapa completo de dónde está cada cosa está en [docs/GUIA_Y_MAPA_DEL_PROYECTO.md](docs/GUIA_Y_MAPA_DEL_PROYECTO.md).

## Cómo ejecutarlo

**Requisitos:** JDK 21 o superior y Maven 3.9 o superior (con `JAVA_HOME` apuntando al JDK y `mvn` en el `PATH`). MySQL es **opcional**.

1. *(Opcional)* Copia `.env.example` como `.env` y rellena tus datos de MySQL y tu `GEMINI_API_KEY`.
   - Sin MySQL → la app crea sola una base de datos H2 en `data/`.
   - Sin clave de Gemini → la app funciona igual: la ficha se rellena a mano y la búsqueda usa filtros (CL-04).
2. Arranca la aplicación con una de estas opciones:
   - Doble clic en `ejecutar.bat` o, en la terminal, `.\ejecutar.bat`.
   - `mvn javafx:run`.
   - En VS Code / Antigravity IDE (con el *Extension Pack for Java*): pulsa **F5** o el botón ▶ de la barra superior; el perfil «LudoKey» de `.vscode/launch.json` arranca `Launcher.java`.
3. Para ejecutar las pruebas: `mvn test`. Usan una base de datos H2 **en memoria**, así que nunca tocan tus datos.

### Cuentas de prueba (modo depuración)

Estas cuentas se crean solas al arrancar por primera vez. En la pantalla de login hay dos botones de acceso rápido, uno para `pablo` y otro para `admin`; las demás se escriben a mano:

| Usuario | Contraseña | Rol |
|---|---|---|
| `admin` | `admin` | Administrador |
| `pablo` | `pablo123` | Cliente con 120 puntos (puede probar el canje) |
| `jugador1` | `password` | Cliente |
| `cliente_moroso` | `password` | Cliente sancionado (no puede alquilar) |

Las cuentas nuevas que se registren deben usar una **contraseña fuerte**: 8 caracteres o más, con mayúscula, minúscula, número y símbolo.

> Para empezar de cero, cierra la app y borra la carpeta `data/`.

## Documentación de la entrega

| Documento | Contenido |
|---|---|
| [docs/LudoKey - Documento de Análisis y Diseño v2.0.pdf](<docs/LudoKey - Documento de Análisis y Diseño v2.0.pdf>) | Documento de análisis y diseño v2.0 en PDF, con el estilo de la v1.0; cada cambio indica qué cambia y su motivo |
| [docs/DOCUMENTO_ANALISIS_DISENO_v2.md](docs/DOCUMENTO_ANALISIS_DISENO_v2.md) | El mismo documento v2.0 en Markdown (con capturas en docs/capturas/) |
| [docs/REGISTRO_IA.md](docs/REGISTRO_IA.md) | Registro de uso de IA en la implementación |
| [docs/REFACTORIZACION_Y_OPTIMIZACION.md](docs/REFACTORIZACION_Y_OPTIMIZACION.md) | Las 3 refactorizaciones y las 3 optimizaciones, con el código antes y después |
| [docs/GUIA_Y_MAPA_DEL_PROYECTO.md](docs/GUIA_Y_MAPA_DEL_PROYECTO.md) | Dónde está cada requisito, regla y componente |
| [docs/modelo-datos/](docs/modelo-datos/) | Diagrama entidad-relación y esquema físico |
| [docs/01-analisis-y-requisitos.md](docs/01-analisis-y-requisitos.md) | Entrega anterior (Proyecto Integral I): documento de análisis y diseño v1.0 |
| [docs/02-registro-ia.md](docs/02-registro-ia.md) | Entrega anterior (Proyecto Integral I): registro y evaluación crítica del uso de IA |
