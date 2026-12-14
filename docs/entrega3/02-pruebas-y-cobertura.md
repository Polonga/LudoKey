# 2. Pruebas automatizadas y cobertura (Bloque 2)

## 2.1 Herramientas y configuración

| Herramienta | Versión | Uso |
|---|---|---|
| JUnit 5 (Jupiter) | 5.14.5 | Motor de pruebas. Se usan pruebas parametrizadas (`@CsvSource`, `@ValueSource`, `@NullAndEmptySource`), `@RepeatedTest` y `@TempDir`. |
| Mockito | 5.25.0 | Dobles de prueba para los DAO, el cliente de Gemini y el `TransactionManager` estático (`mockStatic`). |
| H2 (modo MySQL, en memoria) | 2.x | Base de datos de las pruebas de integración. Se crea desde cero en cada ejecución. |
| JaCoCo | 0.8.16 | Cobertura. El informe se genera solo al terminar `mvn test`. |
| Maven Surefire | 3.5.6 | Ejecuta las pruebas. |

Decisiones de configuración (en [pom.xml](../../pom.xml)):

- **Nunca se toca una base de datos real.** Surefire fija `DB_URL=jdbc:h2:mem:gamestore_test;MODE=MySQL…`. También fija contraseñas de prueba (`ADMIN_PASSWORD`, `DEMO_PASSWORD`) que solo existen en esa BBDD temporal, y un fichero de perfiles guardados dentro de `target/`. Así se cumple la restricción del enunciado: no hay pruebas destructivas sobre datos reales.
- **Mockito como agente Java.** Desde el JDK 21 la carga dinámica de agentes muestra avisos y en versiones futuras se bloqueará. Por eso `maven-dependency-plugin` (objetivo `properties`) resuelve la ruta del jar y se pasa con `-javaagent:${org.mockito:mockito-core:jar}`. El agente de JaCoCo se encadena antes con `@{argLine}`.
- **El informe de JaCoCo está ligado a la fase `test`**, así que `mvn test` deja el HTML en `target/site/jacoco/index.html` sin pasos extra.

Comandos:

```bash
mvn test                     # 199 pruebas + informe JaCoCo en target/site/jacoco/index.html
mvn test spotbugs:check      # además, falla si SpotBugs encuentra algún aviso nuevo
mvn -Dtest=IaServiceTest test    # una sola clase
```

## 2.2 Inventario de pruebas

De partida (entregas 1 y 2) había **30 pruebas** en 4 clases. Ahora hay **126 métodos de prueba**, que generan **199 ejecuciones** porque las pruebas parametrizadas cuentan una vez por cada valor.

| Clase | Tipo | Ejecuciones | Qué comprueba |
|---|---|---:|---|
| `model.AlquilerDetalleTest` | Unitaria (JUnit) | 10 | Semáforo de vencimiento, retraso por día empezado, ventana de extensión, cortesía de 72 h |
| `service.CalculadoraImportesTest` | Unitaria (JUnit) | 12 | Precios por semanas, recargo, canje de puntos, puntos ganados, redondeo |
| `security.PasswordPolicyTest` | Unitaria (JUnit) | 10 | Cada requisito de la política por separado; hash nulo o manipulado |
| `security.PasswordTest` | Unitaria (JUnit) | 2 | BCrypt: sin texto claro y con un *salt* distinto en cada hash |
| `security.SeguridadCorreccionesTest` | Unitaria (JUnit) | 27 | Correcciones de la auditoría: longitud máxima, contraseñas y tokens aleatorios, perfiles guardados (`@TempDir`), `exigirCliente` |
| `persistence.DatabaseConnectionTest` | Unitaria (JUnit) | 9 | URL de MySQL segura por defecto; rechazo de parámetros manipulados |
| `service.ia.GeminiClientTest` | Unitaria (JUnit) | 2 | Sin clave real o sin HTTPS no se llama a la IA |
| `ui.ComponentesTest` | Unitaria (JUnit) | 7 | Elección de portada estable y siempre dentro del rango |
| `util.FormatosTest` | Unitaria (JUnit) | 9 | Formato de euros, fechas y duraciones (incluidos los nulos) |
| `service.AuthServiceTest` | Unitaria (**Mockito**) | 28 | Registro, login, enumeración de usuarios, errores de BBDD, perfiles guardados |
| `service.TiendaServiceTest` | Unitaria (**Mockito**) | 14 | Compra y alquiler: stock, concurrencia, RN-01, semanas (también en el presupuesto), autorización |
| `service.IaServiceTest` | Unitaria (**Mockito**) | 25 | Respuestas inventadas o mal formadas de la IA, PEGI, inyección en el *prompt* |
| `service.AdminServiceTest` | Unitaria (**Mockito**) | 11 | Permisos de administrador, lotes de códigos, límites de entrada, locale turco |
| `service.VencimientoServiceTest` | Unitaria (**Mockito**) | 5 | Revocación, sanción, cola de reservas y fallos parciales |
| `service.ReglasNegocioIntegracionTest` | **Integración** (H2) | 23 | Recorrido completo servicio → DAO → SQL de todas las reglas RN-01 a RN-06 |
| `dao.jdbc.BusquedaCatalogoIntegracionTest` | **Integración** (H2) | 5 | Buscador por filtros contra SQL real |
| **Total** | | **199** | 88 unitarias JUnit + 83 con Mockito + 28 de integración |

Resultado de la última ejecución:

```
[INFO] Tests run: 199, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

### Generación de las pruebas con IA y adaptación

La IA (Claude Code) generó los borradores de las clases de prueba a partir de los casos del Bloque 1 y del código de los servicios. Antes de darlas por buenas se revisaron y se adaptaron:

1. **Valores esperados calculados a partir de las reglas, no de la salida del código.** Por ejemplo, 7,50 € = 4,50 € + 2 días × 1,50 €, o "PEGI 17 → 18". Por eso las pruebas del PEGI y del buscador **fallaron con el código original** en lugar de dar por bueno su comportamiento.
2. **Fechas fijas.** En las pruebas unitarias se sustituyó `LocalDateTime.now()` por fechas concretas (10/03/2026 12:00), para que el resultado no dependa del día de ejecución.
3. **Adaptación a las correcciones de seguridad.** Tras SEC-01, las pruebas de integración ya no usan `admin/admin`: leen las contraseñas de prueba de la configuración del `pom.xml`. Tras SEC-02, cada operación abre antes la sesión del cliente que la realiza (`comoCliente(id)`), igual que hace la interfaz.
4. **Mockito en modo estricto** (`MockitoExtension`): un *stub* que la prueba no usa la hace fallar, lo que obliga a que cada simulación tenga sentido.
5. **Pruebas añadidas tras JaCoCo:** el historial y las métricas (`TransaccionDAOImpl`, 22 %) y los presupuestos de renovación (0 %). Detalle en el apartado 2.7.

## 2.3 Pruebas más relevantes: datos usados y resultados

De las 199 ejecuciones, estas 15 son las que más aportan: cubren las reglas que mueven dinero o claves de activación, detectaron los dos defectos reales o verifican correcciones de seguridad. Para cada una se indican los datos exactos, el resultado esperado y el obtenido.

| Nº | Prueba | Tipo | Funcionalidad | Resultado |
|---|---|---|---|---|
| P1 | Compra correcta | Mockito | F2 Compra | ✅ Pasa |
| P2 | Otro cliente se lleva la clave a la vez | Mockito | F2 Compra | ✅ Pasa |
| P3 | Si falla un paso se deshace la compra | Integración | F2 Compra | ✅ Pasa |
| P4 | Máximo dos alquileres (RN-01) | Integración | F2 Alquiler | ✅ Pasa · detecta el mutante M1 |
| P5 | Recargo y canje a la vez | JUnit | F2 Importes | ✅ Pasa |
| P6 | Límite del canje: 99 y 100 puntos | JUnit | F2 Importes | ✅ Pasa · detecta M3 |
| P7 | Ventana de extensión y cortesía de 72 h | JUnit | F2 Plazos | ✅ Pasa · detecta M2 |
| P8 | Reactivación con recargo | Integración | F2 Renovación | ✅ Pasa |
| P9 | El presupuesto coincide con el cobro | Integración | F2 Renovación | ✅ Pasa · detecta M6 |
| P10 | Revocación, sanción y cola FIFO | Integración | F2 Vencimientos | ✅ Pasa · detecta M5 |
| P11 | PEGI propuesto por la IA | JUnit parametrizada | F3 IA | ❌ con el código original → **D-01** → ✅ |
| P12 | Comodines `%` y `_` en el buscador | Integración | F4 Buscador | ❌ con el código original → **D-02** → ✅ |
| P13 | La IA no puede inventar juegos | Mockito | F3 IA | ✅ Pasa |
| P14 | Un cliente no opera en la cuenta de otro | Integración | Seguridad (SEC-02) | ✅ Pasa · detecta M4 |
| P15 | Un error de BBDD no filtra detalles | Mockito | F1 / Seguridad (SEC-07) | ✅ Pasa |

### Datos de prueba

- **Pruebas unitarias y con Mockito:** cada prueba construye sus propios datos en memoria, sin BBDD. Se usan **fechas fijas** (fecha límite del alquiler: 10/03/2026 12:00; "ahora" del proceso de vencimientos: 14/12/2026 12:00), así el resultado no depende del día en que se ejecuten. Datos habituales: cliente id 5 "ana" con 40 puntos; juego id 3 *Celeste* a 19,99 € (venta) y 3,00 €/semana; catálogo simulado para la IA con los juegos 1 *Celeste*, 4 *Hollow Knight* y 7 *Stardew*; contraseña válida `Segura#2026`.
- **Pruebas de integración:** base de datos **H2 en memoria** (`gamestore_test`, modo MySQL) creada desde cero en cada ejecución con el `schema.sql` y el `data.sql` de la aplicación. Contiene 7 juegos del catálogo con sus claves y las cuentas `admin`, `pablo`, `jugador1` y `cliente_moroso`, con contraseñas de prueba fijadas en el `pom.xml`. Cada prueba crea **sus propios** clientes y juegos ("Juego de prueba N", con el número de claves que necesita), así ninguna depende de otra. Para simular el paso del tiempo se mueve la fecha límite del alquiler con SQL (por ejemplo, `DATEADD('HOUR', -30, CURRENT_TIMESTAMP)`).
- **Ningún dato es real:** ni personas, ni correos, ni claves de activación de verdad.

### P1 · Compra correcta: asigna la clave, cobra y suma puntos

| Campo | Detalle |
|---|---|
| Prueba | `TiendaServiceTest.compraCorrecta` · Mockito · CP10 |
| Datos usados | Cliente 5 (40 puntos) con la sesión iniciada; juego 3 *Celeste*, activo, 19,99 €; sin canje. El DAO simulado devuelve la clave libre 80 `CE-AAAA-BBBB`, acepta el cambio de DISPONIBLE a ASIGNADA y la suma de 19 puntos. |
| Resultado esperado | Éxito; el mensaje incluye el código `CE-AAAA-BBBB`; total 19,99 €; la línea de venta guarda la clave 80; se inserta la transacción. |
| Resultado obtenido | ✅ Pasa. |
| Por qué es relevante | Es el camino principal de la funcionalidad que mueve dinero. Comprueba los cuatro efectos de una compra, no solo que "no falle". |

### P2 · Otro cliente se lleva la última clave a la vez

| Campo | Detalle |
|---|---|
| Prueba | `TiendaServiceTest.claveAsignadaAOtroALaVez` · Mockito · CP12 |
| Datos usados | Clave libre 80 `X-1`. El `UPDATE … WHERE estado = 'DISPONIBLE'` simulado devuelve `false`: otro proceso cambió el estado entre la consulta y la asignación. |
| Resultado esperado | Error "La clave acaba de asignarse a otro cliente. Vuelve a intentarlo."; `transaccionDAO.insert` no se llama nunca. |
| Resultado obtenido | ✅ Pasa. |
| Por qué es relevante | Es una situación de concurrencia que no se puede provocar a voluntad con una BBDD real. Garantiza que no se cobra sin entregar la clave. |

### P3 · Si falla un paso, se deshace toda la compra

| Campo | Detalle |
|---|---|
| Prueba | `ReglasNegocioIntegracionTest.siFallaUnPasoSeDeshaceTodaLaCompra` · Integración (H2) |
| Datos usados | Juego nuevo a 10,00 € con 1 clave; cliente nuevo. Un `ClienteDAO` real modificado para que falle en el último paso (sumar los puntos), después de asignar la clave y registrar la venta. |
| Resultado esperado | La compra falla; la clave vuelve a DISPONIBLE (1 clave libre); el cliente tiene 0 transacciones. |
| Resultado obtenido | ✅ Pasa. |
| Por qué es relevante | Comprueba el rollback real de la BBDD (atomicidad). Con un mock no se podría comprobar. |

### P4 · Máximo dos alquileres simultáneos (RN-01)

| Campo | Detalle |
|---|---|
| Prueba | `ReglasNegocioIntegracionTest.maximoDosAlquileresSimultaneos` · Integración · CP14 |
| Datos usados | Cliente nuevo; 3 juegos nuevos a 5,00 €/semana con 1 clave cada uno; dos alquileres de 2 semanas y un tercero de 1 semana. |
| Resultado esperado | Los dos primeros se cobran a 10,00 € cada uno; el tercero se rechaza con un mensaje que cita RN-01. |
| Resultado obtenido | ✅ Pasa. Con el límite cambiado de `>=` a `>` (mutante M1) falla. |
| Por qué es relevante | Es el valor límite de la regla principal del alquiler. |

### P5 · Recargo y canje de puntos a la vez

| Campo | Detalle |
|---|---|
| Prueba | `CalculadoraImportesTest.recargoYCanjeCombinados` · JUnit · CP16 |
| Datos usados | Tarifa de 2 semanas × 4,50 € = 9,00 €; recargo de 4,50 € (3 días × 1,50 €); canje activado con 250 puntos. |
| Resultado esperado | Total 9,00 + 4,50 − 5,00 = **8,50 €**; **8** puntos ganados (1 por euro entero **pagado**, no por el precio sin descuento). |
| Resultado obtenido | ✅ Pasa. |
| Por qué es relevante | Combina tres reglas (RN-02, RN-05 y puntos) en un mismo cálculo de dinero. Un error en el orden de las operaciones daría otro total. |

### P6 · Límite exacto del canje: 99 y 100 puntos

| Campo | Detalle |
|---|---|
| Prueba | `CalculadoraImportesTest.noSePuedeCanjearSinPuntosSuficientes` y `conExactamenteCienPuntosSePuedeCanjear` · JUnit · CP15 |
| Datos usados | Compra de 10,00 € con canje: una vez con 99 puntos y otra con 100. |
| Resultado esperado | Con 99 puntos, `BusinessException`. Con 100, total 5,00 € y 100 puntos canjeados. |
| Resultado obtenido | ✅ Pasa. Con `<` cambiado por `<=` (mutante M3) fallan 2 pruebas. |
| Por qué es relevante | Valor límite clásico: el error típico es exigir "más de 100" en vez de "100 o más". |

### P7 · Ventana de extensión y cortesía de 72 h

| Campo | Detalle |
|---|---|
| Prueba | `AlquilerDetalleTest.laVentanaDeExtensionSeAbreJustoTresDiasAntes` y `cortesiaDeTresDiasYRevocacionDespues` · JUnit · CP17, CP18 |
| Datos usados | Fecha límite fija 10/03/2026 12:00. Extensión: 07/03 11:59:59, 07/03 12:00:00, 10/03 12:00:00 y 10/03 12:00:01. Cortesía: 13/03 12:00 (72 h justas) y 13/03 12:01. |
| Resultado esperado | Extender: no, sí, sí, no. A las 72 h justas aún se puede reactivar; un minuto después se supera la cortesía y toca revocar. |
| Resultado obtenido | ✅ Pasa. Con `> 0` cambiado por `>= 0` (mutante M2) falla. |
| Por qué es relevante | Cada límite se prueba a un segundo o un minuto de distancia, que es donde suelen estar los errores de fechas. |

### P8 · Reactivación con recargo

| Campo | Detalle |
|---|---|
| Prueba | `ReglasNegocioIntegracionTest.vencidoSeSuspendeYSeReactivaConRecargo` · Integración |
| Datos usados | Juego a 4,50 €/semana; alquiler de 1 semana; fecha límite movida a hace 30 horas. |
| Resultado esperado | Tras el proceso de vencimientos la licencia queda SUSPENDIDO y prorrogar se rechaza. Reactivar 1 semana la deja ACTIVO y cobra 4,50 € + 2 días × 1,50 € = **7,50 €** (30 h son 2 días empezados). |
| Resultado obtenido | ✅ Pasa. |
| Por qué es relevante | Recorre la regla RN-02 entera, desde el vencimiento hasta el cobro guardado en la BBDD. |

### P9 · El presupuesto que ve el cliente coincide con lo que se cobra

| Campo | Detalle |
|---|---|
| Prueba | `ReglasNegocioIntegracionTest.elPresupuestoQueVeElClienteCoincideConLoQueSeCobra` · Integración. **Añadida tras el análisis de JaCoCo** (apartado 2.7). |
| Datos usados | Juegos a 4,50 €/semana; cliente con 104 puntos. Prórroga de 2 semanas con canje cuando quedan 2 días. Un segundo alquiler vencido hace 30 h, reactivado 1 semana. Un tercer cliente que pide el presupuesto ajeno. |
| Resultado esperado | Prórroga: presupuesto de 9,00 − 5,00 = **4,00 €**, se cobran 4,00 €, la nueva fecha es la anunciada y quedan 104 − 100 + 4 = 8 puntos. Reactivación: recargo de 3,00 €, 2 días de retraso, presupuesto de **7,50 €** = cobro. El otro cliente recibe `AccesoDenegadoException`. |
| Resultado obtenido | ✅ Pasa. Con el recargo eliminado del presupuesto (mutante M6) falla: `expected: <3.00> but was: <0.00>`. |
| Por qué es relevante | Lo que el cliente ve antes de pagar tenía un 0 % de cobertura. Un presupuesto distinto del cobro sería un error grave de cara al cliente. |

### P10 · Revocación, sanción y cola de reservas FIFO

| Campo | Detalle |
|---|---|
| Prueba | `ReglasNegocioIntegracionTest.masDeTresDiasRevocaSancionaYApartaLaClaveParaLaCola` · Integración · CP19 |
| Datos usados | Juego con 1 sola clave a 4,00 €/semana; tres clientes: "moroso" (alquila 1 semana), "en espera" (reserva porque no queda stock) y "otro". La fecha límite se mueve a hace 4 días. |
| Resultado esperado | La licencia queda REVOCADO; el moroso queda sancionado y no puede reactivar. La clave liberada queda apartada: "otro" no puede comprarla, "en espera" sí, y su reserva pasa a COMPLETADA. El administrador levanta la sanción. |
| Resultado obtenido | ✅ Pasa. Con la sanción invertida (mutante M5) fallan 5 pruebas, esta incluida. |
| Por qué es relevante | Prueba en una sola secuencia tres reglas (RN-03, RN-04 y CL-02) que dependen unas de otras. |

### P11 · Clasificación PEGI propuesta por la IA (defecto D-01)

| Campo | Detalle |
|---|---|
| Prueba | `IaServiceTest.pegiNoOficialNuncaSeRebajaPorDebajoDeLoIndicado` · JUnit parametrizada (11 casos) · CP25 |
| Datos usados | Valor que devuelve la IA → valor esperado: 3→3, 7→7, 12→12, 16→16, 18→18, 0→3, −5→3, 4→7, 13→16, 17→18, 21→18. |
| Resultado esperado | Nunca se rebaja la edad mínima: siempre se elige la clasificación oficial igual o superior. |
| Resultado obtenido | ❌ **Con el código original fallaron 3 casos:** 4→3, 13→12 y 17→16. ✅ Tras la corrección D-01 pasan los 11. |
| Por qué es relevante | Encontró un defecto real con consecuencias legales (un juego para mayores de 17 publicado como PEGI 16). |

### P12 · Comodines `%` y `_` en el buscador (defecto D-02)

| Campo | Detalle |
|---|---|
| Prueba | `BusquedaCatalogoIntegracionTest.elPorcentajeSeBuscaLiteralmente` y `elGuionBajoSeBuscaLiteralmente` · Integración · CP26 |
| Datos usados | Catálogo de 9 juegos: los 7 de `data.sql` más "Completo al 100%" (id 8) y "mod_kit" (id 9), creados por la prueba. Búsquedas: `%`, `100%` y `_`. |
| Resultado esperado | `%` y `100%` → solo el juego 8; `_` → solo el juego 9. |
| Resultado obtenido | ❌ **Con el código original devolvía los 9 juegos:** `[7, 5, 8, 4, 2, 3, 6, 1, 9]`. ✅ Tras la corrección D-02 devuelve `[8]` y `[9]`. |
| Por qué es relevante | Encontró un defecto real que con un mock no se habría visto, porque está en cómo interpreta la BBDD el `LIKE`. |

### P13 · La IA no puede inventar juegos

| Campo | Detalle |
|---|---|
| Prueba | `IaServiceTest.recomendarDescartaIdsInventadosYRepetidos` · Mockito · CP23 |
| Datos usados | Catálogo con los juegos 1, 4 y 7; consulta "algo relajante". La IA simulada responde `[7, 999, 1, 7, -3]`. |
| Resultado esperado | Solo se aceptan los juegos 7 y 1, en ese orden: el 999 y el −3 no existen y el segundo 7 está repetido. |
| Resultado obtenido | ✅ Pasa. |
| Por qué es relevante | Comprueba que la respuesta de la IA se trata como un dato no fiable. |

### P14 · Un cliente no puede operar en la cuenta de otro (SEC-02)

| Campo | Detalle |
|---|---|
| Prueba | `ReglasNegocioIntegracionTest.unClienteConSesionNoPuedeComprarNiVerLaBibliotecaDeOtro` · Integración |
| Datos usados | Juego con 1 clave; clientes "víctima" y "atacante"; sesión iniciada como el atacante. Se intenta comprar a nombre de la víctima y ver su biblioteca e historial; después, alquilar sin sesión. |
| Resultado esperado | "No puedes consultar ni modificar la cuenta de otro cliente."; la víctima tiene 0 transacciones; biblioteca e historial lanzan `AccesoDenegadoException`; sin sesión también se rechaza. |
| Resultado obtenido | ✅ Pasa. Sin la comprobación del id (mutante M4) fallan 3 pruebas, esta incluida. |
| Por qué es relevante | Verifica de punta a punta la corrección de seguridad más importante después de SEC-01. |

### P15 · Un error de base de datos no filtra detalles internos

| Campo | Detalle |
|---|---|
| Prueba | `AuthServiceTest.errorDeBaseDeDatosNoExponeDetallesInternos` · Mockito · CP09 |
| Datos usados | Registro del usuario "pepe". El DAO simulado lanza `SQLException("Table \"CLIENTES\" not found; SQL statement: SELECT * FROM clientes")`. |
| Resultado esperado | Mensaje "No se pudo completar la operación por un error de base de datos…", sin "SQL" ni "CLIENTES"; sin datos devueltos. |
| Resultado obtenido | ✅ Pasa. |
| Por qué es relevante | Una excepción de la dependencia se gestiona sin romper la aplicación ni exponer su estructura interna. |

## 2.4 Pruebas unitarias con JUnit 5 (mínimo 6; hay 88 ejecuciones)

Se priorizó la lógica pura, la que no necesita ni BBDD ni interfaz: cálculo de importes, plazos y políticas. Algunos ejemplos representativos, cada uno relacionado con un caso del Bloque 1:

| Prueba | Caso | Aserciones que la hacen útil |
|---|---|---|
| `CalculadoraImportesTest.recargoYCanjeCombinados` | CP16 | `assertEquals(8.50, total)` y `assertEquals(8, puntosGanados)`: comprueba que los puntos se calculan sobre lo **pagado**, no sobre el precio. |
| `CalculadoraImportesTest.conExactamenteCienPuntosSePuedeCanjear` | CP15 | Límite exacto. Detecta un `<` en lugar de `<=` (mutante M3). |
| `AlquilerDetalleTest.laVentanaDeExtensionSeAbreJustoTresDiasAntes` | CP17 | Cuatro instantes: 1 s antes, justo en el límite, último instante del plazo y 1 s después. |
| `AlquilerDetalleTest.cortesiaDeTresDiasYRevocacionDespues` | CP18 | 72 h justas frente a 72 h + 1 min. |
| `PasswordPolicyTest.cadaRequisitoSeInformaPorSeparado` | CP07 | Parametrizada: comprueba el **mensaje** exacto de cada requisito incumplido, no solo que falle. |
| `SeguridadCorreccionesTest.contrasenaAleatoriaCumpleLaPolitica` | SEC-01 | `@RepeatedTest(20)`: las contraseñas iniciales aleatorias siempre cumplen la política. |
| `ComponentesTest.generoConHashMinimo` | SpotBugs | Usa una cadena cuyo `hashCode()` es `Integer.MIN_VALUE`, el caso que rompía `Math.abs` (apartado 3.4). |

Las aserciones se eligieron para que una prueba solo pase si el comportamiento es el correcto. Por eso se compara el mensaje exacto (`assertEquals`) en vez de un `assertFalse(r.isSuccess())` genérico, y se usa `assertAll` cuando una operación deja varios efectos (cliente creado, correo normalizado, sesión abierta).

## 2.5 Pruebas con Mockito (mínimo 2; hay 5 clases y 83 ejecuciones)

### Qué se simula y por qué

| Dependencia simulada | Motivo |
|---|---|
| DAO (`ClienteDAO`, `ClaveDigitalDAO`, `TransaccionDAO`, `AlquilerDAO`…) | Probar las decisiones del servicio sin BBDD. También permite provocar situaciones imposibles de forzar con una BBDD real, como que otro cliente se lleve la clave entre la consulta y el `UPDATE`, o una `SQLException` a mitad de un proceso. |
| `GeminiClient` | La API real no es determinista, cuesta cuota y necesita una clave que no debe compartirse. Con el mock se prueba qué pasa si la IA inventa ids, devuelve algo que no es JSON o no responde. |
| `TransactionManager` (estático) | Los servicios abren las transacciones con métodos estáticos. El ayudante [TransaccionesSimuladas](../../src/test/java/com/pablo/gamestore/service/TransaccionesSimuladas.java) usa `mockStatic` para ejecutar la operación con una `Connection` simulada y reproduce el contrato real: una `SQLException` se convierte en `DataAccessException`. |

### Ejemplos

**Concurrencia en la compra** (CP12): el `UPDATE … WHERE estado='DISPONIBLE'` devuelve `false` porque otro cliente ganó la carrera.

```java
when(claveDAO.findPrimeraLibre(bd.conn, JUEGO)).thenReturn(Optional.of(new ClaveDigital(80, "X-1", DISPONIBLE, false)));
when(claveDAO.cambiarEstado(bd.conn, 80, DISPONIBLE, ASIGNADA)).thenReturn(false);

OperationResult<Transaccion> r = tienda.comprar(CLIENTE, JUEGO, false);

assertEquals("La clave acaba de asignarse a otro cliente. Vuelve a intentarlo.", r.getMessage());
verify(transaccionDAO, never()).insert(any(), any());      // No se registra ningún cobro
```

**Fallo parcial en los vencimientos** (CP20): la primera revocación lanza un *deadlock* y la segunda tiene que procesarse igualmente.

```java
when(alquilerDAO.revocar(bd.conn, 1)).thenThrow(new SQLException("Deadlock"));
when(alquilerDAO.revocar(bd.conn, 2)).thenReturn(true);

VencimientoService.Resumen resumen = servicio.procesar(AHORA);

assertEquals(1, resumen.revocados());
verify(clienteDAO, never()).setSancionado(bd.conn, 10, true);   // A quien falló no se le sanciona
verify(clienteDAO).setSancionado(bd.conn, 11, true);
```

**La IA no puede inventar juegos** (CP23):

```java
when(gemini.generarJson(anyString())).thenReturn(responde("[7, 999, 1, 7, -3]"));
assertEquals(List.of(7, 1), new IaService(gemini).recomendar("algo relajante", CATALOGO).join().get()
        .stream().map(Videojuego::getId).toList());
```

Otras técnicas empleadas:

- `verifyNoInteractions(...)` para demostrar que una entrada no válida se rechaza **antes** de llegar a la BBDD (CP02, CP13, CP22).
- `ArgumentCaptor` para comprobar que en la BBDD se guarda el hash y no la contraseña ni el token.
- `MockitoExtension` en modo estricto: un *stub* que no se usa hace fallar la prueba, lo que evita pruebas que pasan por casualidad.

### Cuándo NO se ha usado Mockito

No se simula nada cuando lo que hay que comprobar es justo el SQL: el orden de la cola de reservas, el rollback real de una transacción o cómo interpreta la BBDD un `LIKE`. Ahí un mock solo probaría que devuelve lo que se le ha dicho, así que esos casos se cubren con integración (apartado 2.6). Tampoco se simulan las clases de lógica pura (`CalculadoraImportes`, `AlquilerDetalle`, `PasswordPolicy`): no tienen dependencias que aislar.

## 2.6 Pruebas de integración (mínimo 1; hay 2 clases y 28 ejecuciones)

Las dos clases de integración ejecutan el camino real **servicio → DAO JDBC → SQL → H2 en modo MySQL**. Usan el mismo `schema.sql` y el mismo `SchemaInitializer` que la aplicación.

**`ReglasNegocioIntegracionTest`** (23) recorre las reglas de negocio de punta a punta. Algunas de sus pruebas:

- `siFallaUnPasoSeDeshaceTodaLaCompra`: el último paso (sumar los puntos) falla después de asignar la clave y registrar la venta; se comprueba que la clave vuelve a estar disponible y que no queda ningún cargo (rollback real de la transacción).
- `masDeTresDiasRevocaSancionaYApartaLaClaveParaLaCola`: mueve la fecha límite al pasado, ejecuta el proceso de vencimientos y comprueba la revocación, la sanción y que la clave queda apartada para el primero de la cola.
- `elPresupuestoQueVeElClienteCoincideConLoQueSeCobra`: el importe que se enseña al cliente antes de pagar una prórroga o una reactivación es exactamente el que se cobra (añadida tras el análisis de JaCoCo).
- `loteNuevoAtiendePrimeroALaColaEnOrdenFifo`: al cargar claves nuevas se atiende la cola por orden de llegada.
- `unClienteConSesionNoPuedeComprarNiVerLaBibliotecaDeOtro` y `unClienteNoPuedeTocarElAlquilerDeOtro`: verifican la corrección SEC-02 de extremo a extremo.
- `lasContrasenasAntiguasPorDefectoYaNoFuncionan` y `losPerfilesIniciales_permitenEntrarConUnClicSinConocerLaContrasena`: verifican la corrección SEC-01.

**`BusquedaCatalogoIntegracionTest`** (5) prueba el buscador (plan B de la IA) contra SQL real. Fue la que destapó el defecto D-02: con un mock nunca se habría visto, porque el fallo estaba en cómo interpreta la BBDD el `LIKE`.

## 2.7 Cobertura con JaCoCo

### Resumen

![Informe JaCoCo final](img/jacoco-resumen.png)

*Informe final (`target/site/jacoco/index.html`).*

![Informe JaCoCo inicial](img/jacoco-resumen-inicial.png)

*Informe inicial, con las 30 pruebas de las entregas 1 y 2.*

| Alcance | Líneas antes | Líneas después | Ramas antes | Ramas después |
|---|---:|---:|---:|---:|
| Proyecto completo | 41,8 % | **53,2 %** | 33,1 % | **49,1 %** |
| Lógica (sin `controller`, `ui` ni `App`) | 70,8 % | **85,5 %** | 50,2 % | **70,7 %** |

### Por paquete

| Paquete | Líneas antes → después | Ramas antes → después | Comentario |
|---|---|---|---|
| `service` | 73,1 % → **90,8 %** | 59,6 % → **78,5 %** | Núcleo de las reglas de negocio |
| `dao.jdbc` | 73,1 % → **95,7 %** | 45,6 % → **68,6 %** | `TransaccionDAOImpl` pasa del 22 % al 100 %; `VideojuegoDAOImpl` del 43 % al 86 % |
| `security` | 81,8 % → **92,6 %** | 66,7 % → **89,1 %** | |
| `model` | 89,3 % → 92,8 % | 51,7 % → 64,3 % | |
| `persistence` | 61,7 % → 66,5 % | 40,0 % → 54,3 % | La parte de MySQL no se ejecuta en las pruebas (ver limitaciones) |
| `util` | 38,5 % → **100 %** | 16,7 % → **100 %** | |
| `service.ia` | 0 % → 21,7 % | 0 % → 68,8 % | Solo se prueba la configuración, no la llamada HTTP |
| `controller` | 0 % | 0 % | Interfaz JavaFX |
| `ui` | 0 % → 1,3 % | 0 % → 2,8 % | Interfaz JavaFX |

![Detalle del paquete service](img/jacoco-service.png)

*Detalle del paquete `service`: `IaService` pasa del 0 % al 94 %, `BibliotecaService` llega al 95 % y `VencimientoService`, `CalculadoraImportes` y `ServicioBase` quedan al 100 %.*

### Clases con poca cobertura y pruebas añadidas

El informe inicial se revisó clase por clase para localizar la lógica importante sin probar. Esta es la lista y lo que se hizo con cada una:

| Clase | Cobertura inicial (líneas) | Riesgo | Acción | Cobertura final |
|---|---:|---|---|---:|
| `IaService` | 0 % | Acepta lo que responde la IA (PEGI, ids, ficha) | `IaServiceTest` con Gemini simulado (25 ejecuciones). Encontró D-01 | 94 % |
| `TransaccionDAOImpl` | 22 % | Historial del cliente y métricas del administrador sin probar | Prueba de integración `historialYMetricasReflejanCompraYAlquiler` | 100 % |
| `VideojuegoDAOImpl` | 43 % | Buscador (plan B de la IA) sin probar | `BusquedaCatalogoIntegracionTest`. Encontró D-02 | 86 % |
| `BibliotecaService` (presupuestos) | 0 % en `presupuestoProrroga` y `presupuestoReactivacion` | El importe que ve el cliente antes de pagar podía no coincidir con el cobro | Prueba de integración `elPresupuestoQueVeElClienteCoincideConLoQueSeCobra` (P9) | 95 % la clase |
| `AdminService` | 63 % | Carga de lotes de claves y límites de entrada | `AdminServiceTest` con Mockito | 80 % |
| `PasswordUtil` | 50 % | Hash y contraseñas aleatorias | `PasswordPolicyTest` y `SeguridadCorreccionesTest` | 91 % |
| `Formatos` | 38 % | Importes y fechas que ve el usuario | `FormatosTest` | 100 % |
| `DatabaseConnection` | 48 % | URL de conexión a MySQL | `DatabaseConnectionTest` (construcción y validación de la URL) | 63 % |
| `GeminiClient` | 0 % | Envío de la clave API | `GeminiClientTest` (sin clave o sin HTTPS no se llama) | 22 % |
| `controller`, `ui` | 0 % | Interfaz JavaFX | No se prueban: ver la limitación 1 | 0-6 % |

Lo que queda sin cubrir en la lógica es sobre todo código de arranque y de infraestructura: la migración de esquemas antiguos en `SchemaInitializer`, la conexión a un MySQL real y las ramas de error de `TransactionManager`. Ninguna regla de negocio queda sin al menos una prueba.

### Interpretación y limitaciones

La cobertura indica **qué código se ha ejecutado**, no **qué se ha comprobado bien**. Por eso los números se leen junto a estas limitaciones:

1. **La interfaz (`controller`, `ui`) está al 0 %.** Es una decisión consciente: son ~930 líneas de JavaFX que delegan toda la lógica en los servicios. Probarlas exigiría TestFX y un entorno gráfico (propuesta descartada en el apartado 1.4). Se compensa con la verificación manual de la aplicación (capturas `login-perfiles.png` y `tienda-pablo.png`). Por eso se da una segunda cifra **sin la interfaz** (85,5 % de líneas), que es la que mide de verdad la lógica.
2. **`GeminiClient` está al 22 %.** La llamada HTTP real no se prueba: en las pruebas se sustituye por un mock. Se cubre lo que importa para la seguridad (sin clave o sin HTTPS no se llama), pero no los errores de red reales.
3. **La ruta de MySQL no se ejecuta.** Las pruebas usan H2 en modo MySQL, así que el pool de conexiones contra un MySQL real y el *fallback* de MySQL a H2 quedan sin cubrir. La construcción de la URL de MySQL sí se prueba aparte (`DatabaseConnectionTest`).
4. **Una línea cubierta no es una línea verificada.** Para medir si las pruebas **detectan** errores se hizo un experimento de mutación manual: se introdujeron 6 errores típicos en el código, uno cada vez, y las pruebas detectaron los 6 (detalle en el apartado 3.3).
5. **Ramas al 70,7 %.** Muchas de las ramas restantes son caminos defensivos (`if (rs.next())` en DAO, *catch* de errores improbables) cuyo coste de prueba supera su valor.
