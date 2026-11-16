# Guía Integral y Mapa del Proyecto: Game License Manager

> **Autor:** Pablo Lozano  
> **Proyecto:** Game License Manager (DAIA - Curso 2026/27)  
> **Propósito:** Mapa de referencia técnica para localizar **dónde está y cómo funciona cada elemento clave** del proyecto.

---

## 1. Estructura General del Proyecto en el Disco

```
c:\Users\PC04\Desktop\2.DAM\Modulos\Optativa (IA)\Entregable 2\
│
├── .vscode/                                  # Configuración para el entorno Antigravity IDE
│   ├── settings.json                         # Codificación UTF-8 y rutas de código fuente
│   ├── extensions.json                       # Extensiones de Java para Antigravity IDE
│   └── launch.json                           # Perfil F5 para ejecutar la app en Antigravity IDE
│
├── docs/                                     # Documentación formal de la entrega
│   ├── REGISTRO_IA.md                        # Tabla formal de uso crítico de IA (Sección 4 del PDF)
│   └── GUIA_Y_MAPA_DEL_PROYECTO.md           # Este mismo documento (siempre actualizado)
│
├── src/
│   ├── main/
│   │   ├── java/com/pablo/gamestore/
│   │   │   ├── App.java                      # Punto de entrada JavaFX: inicializa BBDD y arranca Login
│   │   │   ├── Launcher.java                 # Main sin herencia de Application (evita errores JVM)
│   │   │   │
│   │   │   ├── model/                        # Entidades del dominio, DTOs y Enums
│   │   │   │   ├── Videojuego.java           # Catálogo de títulos y precios
│   │   │   │   ├── ClaveDigital.java         # Códigos de activación y estados
│   │   │   │   ├── Cliente.java              # Datos del jugador, saldo de puntos y sanciones
│   │   │   │   ├── UsuarioSistema.java       # Credenciales del Administrador
│   │   │   │   ├── Transaccion.java          # Cabecera de compra/alquiler
│   │   │   │   ├── LineaTransaccion.java     # Desglose de videojuegos por operación
│   │   │   │   ├── AlquilerDetalle.java      # Fechas límite, cálculo de mora y semáforo visual
│   │   │   │   ├── Reserva.java              # Cola de espera FIFO
│   │   │   │   ├── BibliotecaItemDTO.java    # Objeto consolidado para la vista "Mi Biblioteca"
│   │   │   │   ├── EstadoClave.java          # Enum: DISPONIBLE, ASIGNADA, EN_ALQUILER
│   │   │   │   ├── TipoTransaccion.java      # Enum: VENTA, ALQUILER
│   │   │   │   ├── EstadoLicencia.java       # Enum: ACTIVO, SUSPENDIDO, REVOCADO
│   │   │   │   └── EstadoReserva.java        # Enum: PENDIENTE, COMPLETADA, CANCELADA
│   │   │   │
│   │   │   ├── dao/                          # Capa de Acceso a Datos (JDBC directo)
│   │   │   │   ├── VideojuegoDAO.java / VideojuegoDAOImpl.java
│   │   │   │   ├── ClaveDigitalDAO.java / ClaveDigitalDAOImpl.java
│   │   │   │   ├── ClienteDAO.java / ClienteDAOImpl.java
│   │   │   │   ├── UsuarioSistemaDAO.java / UsuarioSistemaDAOImpl.java
│   │   │   │   ├── TransaccionDAO.java / TransaccionDAOImpl.java
│   │   │   │   ├── AlquilerDetalleDAO.java / AlquilerDetalleDAOImpl.java
│   │   │   │   └── ReservaDAO.java / ReservaDAOImpl.java
│   │   │   │
│   │   │   ├── service/                      # Capa de Lógica de Negocio y Reglas
│   │   │   │   ├── AuthService.java          # Login admin/cliente y registro seguro
│   │   │   │   ├── TiendaService.java        # Compra, alquiler semanal y reservas FIFO
│   │   │   │   ├── BibliotecaService.java    # Prórrogas, reactivación con mora y revocación
│   │   │   │   ├── AdminService.java         # Gestión de catálogo y lotes de claves
│   │   │   │   ├── IaService.java            # API Gemini (asíncrono, timeout 4s y fallback)
│   │   │   │   └── OperationResult.java      # Envoltorio de respuestas de servicio
│   │   │   │
│   │   │   ├── controller/                   # Controladores JavaFX (Capa de Presentación)
│   │   │   │   ├── LoginController.java      # Gestión de login y formulario de registro
│   │   │   │   ├── TiendaController.java     # Catálogo visual, modales de compra/alquiler y búsqueda IA
│   │   │   │   ├── BibliotecaController.java # Mi Biblioteca con semáforos, prórrogas y reactivación
│   │   │   │   └── AdminController.java      # Formulario alta IA, lotes de claves y tabla de gestión
│   │   │   │
│   │   │   └── util/                         # Utilidades transversales
│   │   │       ├── DatabaseConnection.java   # HikariCP + conmutación MySQL/H2
│   │   │       ├── PasswordUtil.java         # Hashing BCrypt con salting (RNF-01)
│   │   │       ├── SessionContext.java       # Sesión en memoria del usuario autenticado
│   │   │       └── ViewNavigator.java        # Gestor de cambio de escenas y alertas en JavaFX
│   │   │
│   │   └── resources/
│   │       ├── sql/
│   │       │   ├── schema.sql                # DDL con las 8 tablas, FK y restricciones UNIQUE
│   │       │   └── data.sql                  # Datos semilla (usuarios, catálogo, claves)
│   │       ├── com/pablo/gamestore/views/    # Vistas FXML
│   │       │   ├── login-view.fxml           # Pantalla de inicio de sesión y registro
│   │       │   ├── tienda-view.fxml          # Catálogo interactivo con tarjetas y buscador IA
│   │       │   ├── biblioteca-view.fxml      # Panel "Mi Biblioteca" con código de semáforo
│   │       │   └── admin-view.fxml           # Panel exclusivo para administradores
│   │       └── com/pablo/gamestore/css/
│   │           └── styles.css                # Hoja de estilo global (Tema Gamer oscuro)
│   │
│   └── test/java/com/pablo/gamestore/
│       ├── AppTest.java                      # Comprobación de configuración JUnit
│       ├── PersistenceTest.java              # Pruebas de BBDD, DAOs y BCrypt
│       └── BusinessRulesTest.java            # Pruebas de reglas de negocio RN-01 a RN-06
│
├── .env.example                              # Plantilla de credenciales segura
├── .gitignore                                # Exclusiones de Git (evita subir .class, .env, etc.)
├── ejecutar.bat                              # Script de arranque en un clic para Windows
├── pom.xml                                   # Configuración de dependencias Maven y Java 21
└── README.md                                 # Documento de presentación del proyecto
```

---

## 2. Dónde está la Interfaz de Usuario (JavaFX FXML + Controladores)

| Vista FXML | Controlador Java | Propósito y Controles Principales |
|:---|:---|:---|
| `login-view.fxml` | `LoginController.java` | Formulario dual: Pestaña *"Iniciar Sesión"* (autentica admin o cliente con BCrypt) y Pestaña *"Crear Cuenta"* (valida unicidad de usuario/email). Incluye botones de acceso rápido de prueba (`pablo` y `admin`). |
| `tienda-view.fxml` | `TiendaController.java` | Catálogo visual con tarjetas (`game-card`). Barra superior con saldo de puntos y usuario. Barra de búsqueda dual: campo de texto en lenguaje natural con botón *"Recomendar con IA"* (`btnBuscarIa`) y selector de género tradicional. Modales emergentes para comprar, alquilar seleccionando semanas (con cálculo automático de fecha límite) y unirse a lista de espera FIFO si no hay claves. |
| `biblioteca-view.fxml` | `BibliotecaController.java` | Panel personal donde el jugador ve sus licencias. Barra de leyenda con los 3 colores del semáforo visual (Verde, Naranja, Rojo). Para alquileres en plazo muestra botón *"Extender Alquiler"*; para alquileres en periodo de cortesía muestra *"Reactivar (+ Recargo)"* calculando los 1,50 €/día de demora. |
| `admin-view.fxml` | `AdminController.java` | Pestaña 1: Formulario de alta con botón *"✨ Autocompletar con IA (Gemini)"* que rellena sinopsis, género y PEGI asíncronamente. Pestaña 2: Inyección de lotes de claves al almacén. Pestaña 3: Tabla general de títulos con opción de *"Baja Lógica"* y estado de stock. |
| `styles.css` | N/A (CSS global) | Tema oscuro moderno (#121418, #1b1e24). Clases de estilo para tarjetas, tags de género, insignias PEGI, botones temáticos (`btn-ia`, `btn-primary`, `btn-success`, `btn-warning`) y semáforos (`semaforo-verde`, `semaforo-naranja`, `semaforo-rojo`). |
| N/A | `ViewNavigator.java` | Mantiene la referencia al `primaryStage` de JavaFX y ofrece los métodos estáticos `loadView(...)` para alternar entre pantallas y `showAlert(...)` para emitir diálogos de aviso e información. |

---

## 3. Dónde está cada Regla de Negocio (RN-01 a RN-06)

| Regla de Negocio | ¿En qué fichero está? | ¿Qué método o clase la implementa? | ¿Cómo funciona exactamente? |
|:---|:---|:---|:---|
| **RN-01:** Límite de 2 alquileres simultáneos | `TiendaService.java`<br>`AlquilerDetalleDAOImpl.java` | `alquilarVideojuego(...)`<br>`countAlquileresActivosCliente(...)` | Antes de alquilar, consulta cuántas licencias en estado `ACTIVO` o `SUSPENDIDO` tiene el cliente. Si es $\ge 2$, deniega la operación con un mensaje explicativo. |
| **RN-02:** Cómputo semanal y recargo de mora | `AlquilerDetalle.java`<br>`BibliotecaService.java` | `calcularPenalizacion()`<br>`reactivarAlquilerConDemora(...)` | Los alquileres se computan en múltiplos exactos de 7 días naturales. Si vence, se calcula: `1,50 € * diasDemora`. Para reactivar dentro de los 3 días de cortesía, cobra la mora más la nueva semana. |
| **RN-03:** Revocación tras >3 días y sanción | `AlquilerDetalle.java`<br>`BibliotecaService.java` | `debeRevocarse()`<br>`procesarVencimientosAutomatizados()` | Si `diasDemora > 3`, el sistema marca la licencia como `REVOCADO`, sanciona la cuenta en BBDD (`sancionado = true`) bloqueando nuevos alquileres, y libera la clave digital. |
| **RN-04:** Prioridad estricta cola FIFO de reservas | `ReservaDAOImpl.java`<br>`BibliotecaService.java`<br>`AdminService.java` | `findPrimeraPendienteFIFO(...)`<br>`procesarVencimientosAutomatizados()`<br>`cargarLoteClaves(...)` | Ordena con `ORDER BY fecha_reserva ASC, id ASC LIMIT 1`. Cuando se libera una clave o el admin inyecta un nuevo lote, se adjudica primero al usuario más antiguo en cola antes de ofrecerla en la tienda pública. |
| **RN-05:** Canje de puntos de fidelización | `TiendaService.java`<br>`Cliente.java` | `comprarVideojuego(...)`<br>`alquilarVideojuego(...)` | Cada compra/alquiler suma 1 punto por cada euro gastado. Si el usuario tiene $\ge 100$ puntos y marca la casilla de canje en el modal de compra/alquiler, se le descuentan 100 puntos y se aplican 5,00 € de rebaja directa al total. |
| **RN-06:** No duplicidad en biblioteca | `AlquilerDetalleDAOImpl.java`<br>`TiendaService.java` | `tieneLicenciaActiva(...)`<br>`comprarVideojuego(...)` | Comprueba si el cliente ya tiene una compra definitiva (`VENTA`) o un alquiler en vigor (`ACTIVO` o `SUSPENDIDO`) del mismo videojuego. Si existe, no permite volver a comprarlo ni alquilarlo. |

---

## 4. Dónde está la Persistencia y la Base de Datos

* **Definición de tablas:** `src/main/resources/sql/schema.sql`
  * Contiene las 8 tablas normalizadas (`usuarios_sistema`, `clientes`, `videojuegos`, `claves_digitales`, `transacciones`, `lineas_transaccion`, `alquiler_detalles`, `reservas`).
  * Incluye la relación satélite 1:1 mediante la restricción `transaccion_id INT NOT NULL UNIQUE` en `alquiler_detalles`.
* **Datos iniciales:** `src/main/resources/sql/data.sql`
  * Contiene el administrador `admin`, clientes de prueba (`pablo` con 120 puntos, `cliente_moroso` sancionado), 7 videojuegos de varios géneros y lotes de claves de activación.
* **Gestor de conexiones con resiliencia:** `src/main/java/com/pablo/gamestore/util/DatabaseConnection.java`
  * Administra el pool con **HikariCP**.
  * Intenta conectar al servidor **MySQL 8.x** local; si el servicio de MySQL no está levantado en el equipo, conmuta automáticamente a una base de datos embebida **H2 en modo MySQL**.
  * Si la base de datos está vacía, ejecuta automáticamente `schema.sql` y `data.sql`, por lo que **funciona a la primera en cualquier ordenador de evaluación sin necesidad de instalar o configurar nada**.

---

## 5. Dónde están los DAOs y el Control Transaccional ACID

* **Ubicación:** `src/main/java/com/pablo/gamestore/dao/`
  * `VideojuegoDAOImpl.java`: CRUD del catálogo y conteo de claves libres.
  * `ClaveDigitalDAOImpl.java`: Búsqueda de primera clave libre (`findPrimeraDisponible`) e inyección por lotes (`saveBatch`).
  * `ClienteDAOImpl.java`: Búsqueda por username/email, actualización de puntos y control de sanción.
  * `TransaccionDAOImpl.java`: Inserción atómica de cabecera y líneas en un único bloque.
  * `AlquilerDetalleDAOImpl.java`: Fechas límite, comprobación de duplicidades y consulta de licencias vencidas.
  * `ReservaDAOImpl.java`: Gestión de la lista de espera con orden estricto FIFO.
  * `UsuarioSistemaDAOImpl.java`: Búsqueda de administradores.
* **Control Transaccional ACID (RNF-03 y CL-05):**
  * Todos los DAOs disponen de sobrecargas que aceptan un objeto `Connection` externo.
  * En `TiendaService.java` y `BibliotecaService.java` las operaciones de compra y alquiler se ejecutan con control explícito:
    ```java
    conn.setAutoCommit(false);
    // 1. Modificar estado de clave
    // 2. Registrar transacción y líneas
    // 3. Registrar AlquilerDetalle si aplica
    // 4. Actualizar puntos del cliente
    conn.commit(); // Si todo sale bien
    // En caso de fallo:
    conn.rollback(); // Clave no se pierde ni se cobra cargo fantasma
    ```

---

## 6. Dónde está la Lógica de Negocio y los Servicios

* **Ubicación:** `src/main/java/com/pablo/gamestore/service/`
  * **`AuthService.java`:** Valida inicio de sesión (distingue admin/cliente) y registra nuevos usuarios validando que no existan correos o usuarios repetidos (**CL-03**).
  * **`TiendaService.java`:** Coordina la exploración del catálogo, compras definitivas, alquileres semanales y suscripción a la cola de reservas FIFO.
  * **`BibliotecaService.java`:** Consulta los juegos del usuario, genera los datos para el semáforo visual (Verde, Naranja, Rojo), tramita prórrogas dentro de plazo, reactiva licencias con recargo de mora durante los 3 días de cortesía y ejecuta el proceso desatendido de revocación y asignación a reservas.
  * **`AdminService.java`:** Alta, edición y baja lógica de títulos, además de la inyección de paquetes de códigos.
  * **`IaService.java`:** Comunicación con la API REST de Google Gemini:
    * Autocompleta sinopsis, género y PEGI a partir del título (**CU-02**, **RF-03**).
    * Búsqueda semántica en lenguaje natural (**CU-07**, **RF-04**).
    * **Tolerancia a fallos (RNF-05, CL-04):** Timeout estricto de 4 segundos vía `java.net.http.HttpClient` asíncrono y motor de fallback algorítmico local para seguir funcionando si no hay conexión o no hay API key.

---

## 7. Dónde está la Seguridad y la Sesión

* **Hashing con Salting de Contraseñas (RNF-01):**
  * `src/main/java/com/pablo/gamestore/util/PasswordUtil.java`
  * Utiliza la librería **jBCrypt** con 10 rondas de salt para almacenar y comprobar credenciales de forma segura.
* **Contexto de Sesión:**
  * `src/main/java/com/pablo/gamestore/util/SessionContext.java`
  * Guarda en memoria el usuario actualmente logueado para que toda la aplicación sepa si está navegando un cliente (`getCurrentCliente()`) o el administrador (`getCurrentAdmin()`).

---

## 8. Dónde están las Pruebas y la Documentación de la Entrega

* **Pruebas Automatizadas:** `src/test/java/com/pablo/gamestore/`
  * `AppTest.java`: Prueba base de JUnit 5.
  * `PersistenceTest.java`: Verifica la conexión con HikariCP, ejecución del esquema SQL, DAOs y hashing BCrypt.
  * `BusinessRulesTest.java`: Comprueba una a una las 6 reglas de negocio (RN-01 a RN-06), el canje de puntos, el bloqueo por mora y el fallback de IA.
* **Registro de Uso de IA:** `docs/REGISTRO_IA.md`
  * Tabla exigida por el apartado 4 del PDF del Entregable 2 con las intervenciones de estructuración (3.1), persistencia (3.2), servicios (3.3) e interfaz (3.2/3.3).
* **Guía de Ejecución y Presentación:** `README.md`
  * Presenta la descripción del sistema, prerrequisitos (Java 21, Maven), variables de entorno e instrucciones para ejecutar tanto por consola como en VS Code.

---

## 9. Cómo Iniciar y Ver la Aplicación en Pantalla

Existen dos formas directas y sencillas de arrancar la aplicación en Antigravity IDE:

### Método A: Terminal integrada de Antigravity IDE (Directo y sin esperas)
1. En el menú superior de Antigravity IDE, abre **Terminal** -> **New Terminal** (o pulsa Ctrl + `).
2. Escribe:
   ```powershell
   .\ejecutar.bat
   ```
3. Pulsa Enter. Se abrirá inmediatamente la ventana gráfica del programa.

### Método B: Ejecutar con F5 en Antigravity IDE
1. Abre el archivo `Launcher.java` ubicado en `src/main/java/com/pablo/gamestore/Launcher.java`.
2. Pulsa en el botón **"Run"** que aparece encima de `main` o pulsa la tecla **`F5`**.
3. Se abrirá la ventana gráfica del **Login** con el tema oscuro.

