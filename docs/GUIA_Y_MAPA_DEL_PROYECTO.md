# Guía y mapa del proyecto

Esta guía sirve para saber **dónde está cada cosa y cómo funciona**. Todas las rutas Java parten de `src/main/java/com/pablo/gamestore/`.

---

## 1. Estructura de carpetas

Los paquetes siguen las capas del apartado 6.11 del documento de diseño. Las llamadas van siempre de arriba abajo: `controller` → `service` → `dao` → `persistence`.

```
Entregable 2/
├── pom.xml                      Dependencias Maven (JavaFX, MySQL, H2, HikariCP, BCrypt, Gson, dotenv, JUnit)
├── ejecutar.bat                 Arranque en un clic (Windows)
├── .env.example                 Plantilla de configuración (el .env real no se sube)
├── docs/                        Documentación de la entrega
│   └── modelo-datos/            Diagrama E-R y esquema físico
└── src/
    ├── main/java/com/pablo/gamestore/
    │   ├── App.java / Launcher.java   Arranque: BBDD, control de caducidades en segundo plano, login
    │   │
    │   ├── controller/   CAPA DE PRESENTACIÓN: un controlador por pantalla
    │   ├── ui/           Apoyo de la presentación: navegación con control de rol, diálogos, notificaciones
    │   │
    │   ├── service/      CAPA DE NEGOCIO: reglas RN-01…RN-06, transacciones, IA
    │   │   └── ia/       Cliente HTTP de Google Gemini
    │   ├── dto/          Objetos que viajan entre servicio e interfaz
    │   │
    │   ├── dao/          CAPA DE ACCESO A DATOS: interfaces (qué se puede pedir a la BBDD)
    │   │   └── jdbc/     Implementaciones con SQL (cómo se pide)
    │   ├── persistence/  Pool de conexiones, creación del esquema y TransactionManager
    │   │
    │   ├── model/        Entidades del apartado 6.10 + ReglasNegocio (constantes)
    │   ├── security/     BCrypt, política de contraseñas, sesión y roles
    │   ├── config/       Lectura del .env (AppConfig) y nombre del programa
    │   └── util/         Formato de euros y fechas
    │
    ├── main/resources/
    │   ├── sql/schema.sql       Tablas, claves foráneas, UNIQUE y CHECK
    │   ├── sql/data.sql         Catálogo y claves de prueba
    │   ├── com/pablo/gamestore/views/*.fxml   Pantallas
    │   ├── com/pablo/gamestore/css/styles.css Tema visual (paleta al principio del fichero)
    │   └── simplelogger.properties            Configuración del log
    │
    └── test/java/...     Pruebas unitarias y de integración (BBDD H2 en memoria)
```

**Nombre del programa:** está en una sola constante, `config/AppConfig.java` → `NOMBRE_APP`. Al cambiarla cambia en todas las ventanas.

---

## 2. Pantallas (capa de presentación)

| Pantalla (FXML) | Controlador | Qué hace | Caso de uso |
|---|---|---|---|
| `login-view.fxml` | `LoginController` | Inicio de sesión y registro, con indicador de contraseña fuerte. Incluye los dos botones de acceso rápido del modo depuración (`pablo` y `admin`). | CU-01 |
| `tienda-view.fxml` | `TiendaController` | Tarjetas del catálogo, buscador con IA, filtros por género y precio, diálogos de compra, alquiler y reserva. | CU-03, CU-05, CU-06, CU-07 |
| `biblioteca-view.fxml` | `BibliotecaController` | Pestañas *Mis juegos* (semáforo, contador, clave, extender/reactivar), *Historial de compras* y *Mis reservas*. | CU-04, RF-08 |
| `admin-view.fxml` | `AdminController` | Pestañas *Resumen* (métricas e ingresos, auditoría), *Catálogo* (alta, edición y baja con IA), *Claves digitales* (distingue las claves apartadas para una reserva), *Reservas FIFO* y *Cuentas*. | CU-02, RF-01, RF-02 |

Utilidades de la capa (`ui/`):

| Clase | Para qué sirve |
|---|---|
| `Vista` | Enumerado con cada pantalla: su FXML, título, tamaño y **rol necesario** (RF-10). |
| `ViewNavigator` | Cambia de pantalla. Si el rol no es el adecuado, devuelve al login. |
| `Notificacion` | Avisos no intrusivos tipo "toast" que desaparecen solos (fallos de IA, CL-04). |
| `Dialogos` | Confirmaciones modales con el tema oscuro. |
| `DialogoPago` | El diálogo de pago que comparten compra, alquiler, prórroga y reactivación: semanas, canje de puntos y desglose recalculado en vivo. |
| `Tablas` | Columnas que guardan el valor real (número, importe, fecha) para que al ordenar no se comparen textos. |
| `Componentes` | Chips, PEGI, carátulas generadas (no hay imágenes en el catálogo), filas de datos, notas, la cabecera del cliente y estados vacíos. |

---

## 3. Dónde está cada regla de negocio

| Regla | Dónde se cumple | Cómo |
|---|---|---|
| **RN-01** Máximo 2 alquileres | `TiendaService.alquilar()` + `AlquilerDetalleDAO.contarAlquileresVigentes()` | Cuenta los alquileres ACTIVO o SUSPENDIDO. Si ya hay 2, lanza `BusinessException` y se hace rollback. |
| **RN-02** Semanas de 7 días y recargo de 1,50 €/día | `CalculadoraImportes.sumarSemanas()`, `AlquilerDetalle.diasDemora()` / `calcularPenalizacion()`, `BibliotecaService.reactivar()` | Cada día de retraso empezado cuenta como uno. Al reactivar se cobra la tarifa semanal más el recargo. |
| **RN-07** Una extensión por alquiler (1–2 semanas, en los 3 últimos días) | `AlquilerDetalle.puedeRenovarse()` / `estaEnVentanaExtension()`, `BibliotecaService.prorrogar()` y `reactivar()`, `AlquilerDetalleDAO.aplicarExtension()` | El `UPDATE` suma 1 a `renovaciones` solo si aún es 0, así que no se puede extender dos veces. Si vence tras usarla, `VencimientoService` cierra el alquiler sin sanción y libera la clave. |
| **RN-03** Revocación tras más de 3 días y restricción de la cuenta | `VencimientoService.procesar()`, `AlquilerDetalle.superaPeriodoCortesia()` | Pasadas 72 h desde el vencimiento: licencia REVOCADO, cliente `sancionado = true` y clave liberada. La restricción la levanta el administrador en *Cuentas*. |
| **RN-04** Prioridad FIFO de la cola de reservas | `AsignadorReservas.asignarClaveLibre()`, que usan `AdminService.cargarLoteClaves()` y `VencimientoService` | La clave liberada o nueva se **aparta** para el primero de la cola (`reservas.clave_digital_id`). Deja de contar como stock público y solo ese cliente puede comprarla o alquilarla. |
| **RN-05** Puntos de fidelidad | `CalculadoraImportes.calcular()`, `ClienteDAO.actualizarPuntos()` | 1 punto por euro entero pagado. Canje de 100 puntos por 5 €, también en prórrogas. La actualización es atómica y no puede dejar el saldo en negativo. |
| **RN-06** Sin duplicados en la biblioteca | `TiendaService.comprobarNoDuplicado()` + `AlquilerDetalleDAO.tieneLicenciaVigente()` | Si ya hay una compra o un alquiler vigente de ese título, la operación se bloquea. |

Las constantes de todas las reglas (2, 7, 1,50, 3, 100, 5,00) están juntas en `model/ReglasNegocio.java`.

### Casos límite

| Caso | Dónde |
|---|---|
| **CL-01** Sin claves disponibles | La tarjeta muestra "Apuntarme a la lista de espera". Además, `TiendaService.obtenerClave()` lo vuelve a comprobar en la capa de negocio. |
| **CL-02** Prórroga fuera de plazo o doble cobro | `BibliotecaService.reactivar()` rechaza la operación si se superan los 3 días. El botón se desactiva tras el primer clic. `actualizarVigencia()` solo actualiza si el estado no ha cambiado entretanto. |
| **CL-03** Duplicados | Restricciones `UNIQUE` en `schema.sql`, validación en `AuthService.registrarCliente()` y comprobación de códigos repetidos en `AdminService.cargarLoteClaves()`. |
| **CL-04** Fallo de la IA | `GeminiClient` aplica un *timeout* de 4 s y nunca lanza excepciones. Si la IA falla, el administrador recibe un aviso y rellena la ficha a mano, y el cliente pasa automáticamente al filtro por texto, género y precio. |
| **CL-05** Cierre a mitad de una operación | `TransactionManager.enTransaccion()`: `setAutoCommit(false)` → `commit()`, y `rollback()` ante cualquier excepción. |

---

## 4. Transacciones: cómo funciona una compra

```java
// TiendaService.comprar()
enTransaccion(conn -> {                 // TransactionManager: setAutoCommit(false)
    cargarCliente / cargarJuegoActivo   // Validaciones
    comprobarNoDuplicado                // RN-06
    obtenerClave                        // Clave apartada (RN-04) o primera libre (CL-01)
    asignarClave(DISPONIBLE → ASIGNADA) // UPDATE ... WHERE estado = 'DISPONIBLE'
    transaccionDAO.insert               // Cabecera + línea con la clave entregada
    aplicarPuntos                       // RN-05
    reservaDAO.completar (si venía de la cola)
});                                     // commit(); ante cualquier excepción → rollback()
```

- **El servicio decide** qué pasos forman la transacción. **El DAO solo ejecuta SQL** sobre la conexión que recibe.
- `asignarClave` usa `WHERE estado = 'DISPONIBLE'`. Si otra operación se adelanta, el `UPDATE` no afecta a ninguna fila, la operación falla y se deshace todo. Así no se puede vender dos veces la misma clave.
- El test `siFallaUnPasoSeDeshaceTodaLaCompra` lo comprueba: provoca un fallo en el último paso y verifica que la clave sigue DISPONIBLE y que no queda ningún cargo registrado.

---

## 5. Base de datos

- **Esquema:** `src/main/resources/sql/schema.sql`. Tiene 8 tablas, con FK, `UNIQUE`, `CHECK` (estados, PEGI, precios mayores que 0 y puntos de 0 o más) e índices para las consultas frecuentes.
- **Conexión:** `persistence/DatabaseConnection.java`. Usa el `DB_URL` de los tests si existe. Si no, intenta MySQL con los datos del `.env` y, si MySQL no responde en 3 s, usa H2 en `./data/`.
- **Creación automática:** `persistence/SchemaInitializer.java`. Si la BBDD está vacía, ejecuta `schema.sql` y `data.sql` y crea las cuentas de prueba con hash BCrypt, todo en una única transacción. Si la BBDD es de la versión anterior, añade las columnas nuevas.
- **Diagrama:** [modelo-datos/README.md](modelo-datos/README.md).

---

## 6. Servicios (capa de negocio)

| Servicio | Responsabilidad |
|---|---|
| `AuthService` | Login (admin o cliente) y registro con validaciones y contraseña fuerte. |
| `TiendaService` | Catálogo, filtros, compra, alquiler y reserva. |
| `BibliotecaService` | Biblioteca del cliente, historial, prórroga y reactivación. Cada pago queda registrado como transacción y suma puntos. |
| `VencimientoService` | Proceso automático de caducidades: suspensión (RN-02), revocación (RN-03) y reasignación a la cola (RN-04). Se ejecuta al arrancar, cada 15 min y al abrir la biblioteca. |
| `AdminService` | Catálogo, lotes de claves, colas, cuentas, métricas y auditoría. Cada método comprueba el rol admin (RF-10). |
| `IaService` + `ia/GeminiClient` | Autocompletar la ficha (RF-03) y recomendar títulos (RF-04) con el modelo `gemini-3.5-flash-lite` (configurable en `.env`). La IA no puede inventar juegos: solo se aceptan ids que existan en el catálogo. |
| `CalculadoraImportes` | Importes, descuentos, recargos, puntos y fechas, sin acceso a la BBDD. |
| `AsignadorReservas` | RN-04 implementada en un solo sitio. |
| `ServicioBase` | Convierte las excepciones en `OperationResult` con un mensaje para el usuario. |

---

## 7. Seguridad

- **Contraseñas:** se guardan con `security/PasswordUtil` (BCrypt, coste 12, salt aleatorio). Nunca se guardan en texto claro.
- **Registro:** `security/PasswordPolicy` exige 8 caracteres o más con mayúscula, minúscula, número y símbolo. Las cuentas de prueba no se ven afectadas.
- **Login:** el mensaje de error es el mismo si falla el usuario o la contraseña, para no revelar qué usuarios existen.
- **Roles (RF-10):** se comprueban dos veces, en `ViewNavigator` (pantallas) y en `AdminService` (`SessionContext.exigirAdmin()`).
- **Propiedad:** un cliente no puede prorrogar ni reactivar un alquiler que no es suyo (`BibliotecaService.cargarAlquilerDelCliente`).
- **SQL:** todas las consultas usan `PreparedStatement`, lo que evita la inyección SQL.
- **Secretos:** la API key de Gemini se lee del `.env` (no se sube a Git) y viaja en la cabecera `x-goog-api-key`, no en la URL.

---

## 8. Pruebas

```
mvn test
```

| Clase de test | Qué prueba |
|---|---|
| `model/AlquilerDetalleTest` | Días de demora, recargo, cortesía de 72 h y semáforo, con fechas fijas. |
| `service/CalculadoraImportesTest` | Puntos, canje, total nunca negativo, semanas de 7 días. |
| `security/PasswordTest` | BCrypt con salt y política de contraseñas. |
| `service/ReglasNegocioIntegracionTest` | RN-01…RN-06, CL-01…CL-05, RF-10 y la propiedad de los alquileres, contra H2 en memoria. |
