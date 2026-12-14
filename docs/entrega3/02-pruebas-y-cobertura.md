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
mvn test                     # 198 pruebas + informe JaCoCo en target/site/jacoco/index.html
mvn test spotbugs:check      # además, falla si SpotBugs encuentra algún aviso nuevo
mvn -Dtest=IaServiceTest test    # una sola clase
```

## 2.2 Inventario de pruebas

De partida (entregas 1 y 2) había **30 pruebas** en 4 clases. Ahora hay **125 métodos de prueba**, que generan **198 ejecuciones** porque las pruebas parametrizadas cuentan una vez por cada valor.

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
| `service.ReglasNegocioIntegracionTest` | **Integración** (H2) | 22 | Recorrido completo servicio → DAO → SQL de todas las reglas RN-01 a RN-06 |
| `dao.jdbc.BusquedaCatalogoIntegracionTest` | **Integración** (H2) | 5 | Buscador por filtros contra SQL real |
| **Total** | | **198** | 88 unitarias JUnit + 83 con Mockito + 27 de integración |

Resultado de la última ejecución:

```
[INFO] Tests run: 198, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

## 2.3 Pruebas unitarias con JUnit 5 (mínimo 6; hay 88 ejecuciones)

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

## 2.4 Pruebas con Mockito (mínimo 2; hay 5 clases y 83 ejecuciones)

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

No se simula nada cuando lo que hay que comprobar es justo el SQL: el orden de la cola de reservas, el rollback real de una transacción o cómo interpreta la BBDD un `LIKE`. Ahí un mock solo probaría que devuelve lo que se le ha dicho, así que esos casos se cubren con integración (apartado 2.5). Tampoco se simulan las clases de lógica pura (`CalculadoraImportes`, `AlquilerDetalle`, `PasswordPolicy`): no tienen dependencias que aislar.

## 2.5 Pruebas de integración (mínimo 1; hay 2 clases y 27 ejecuciones)

Las dos clases de integración ejecutan el camino real **servicio → DAO JDBC → SQL → H2 en modo MySQL**. Usan el mismo `schema.sql` y el mismo `SchemaInitializer` que la aplicación.

**`ReglasNegocioIntegracionTest`** (22) recorre las reglas de negocio de punta a punta. Algunas de sus pruebas:

- `siFallaUnPasoSeDeshaceTodaLaCompra`: el último paso (sumar los puntos) falla después de asignar la clave y registrar la venta; se comprueba que la clave vuelve a estar disponible y que no queda ningún cargo (rollback real de la transacción).
- `masDeTresDiasRevocaSancionaYApartaLaClaveParaLaCola`: mueve la fecha límite al pasado, ejecuta el proceso de vencimientos y comprueba la revocación, la sanción y que la clave queda apartada para el primero de la cola.
- `loteNuevoAtiendePrimeroALaColaEnOrdenFifo`: al cargar claves nuevas se atiende la cola por orden de llegada.
- `unClienteConSesionNoPuedeComprarNiVerLaBibliotecaDeOtro` y `unClienteNoPuedeTocarElAlquilerDeOtro`: verifican la corrección SEC-02 de extremo a extremo.
- `lasContrasenasAntiguasPorDefectoYaNoFuncionan` y `losPerfilesIniciales_permitenEntrarConUnClicSinConocerLaContrasena`: verifican la corrección SEC-01.

**`BusquedaCatalogoIntegracionTest`** (5) prueba el buscador (plan B de la IA) contra SQL real. Fue la que destapó el defecto D-02: con un mock nunca se habría visto, porque el fallo estaba en cómo interpreta la BBDD el `LIKE`.

## 2.6 Cobertura con JaCoCo

### Resumen

![Informe JaCoCo final](img/jacoco-resumen.png)

*Informe final (`target/site/jacoco/index.html`).*

![Informe JaCoCo inicial](img/jacoco-resumen-inicial.png)

*Informe inicial, con las 30 pruebas de las entregas 1 y 2.*

| Alcance | Líneas antes | Líneas después | Ramas antes | Ramas después |
|---|---:|---:|---:|---:|
| Proyecto completo | 41,8 % | **52,4 %** | 33,1 % | **49,1 %** |
| Lógica (sin `controller`, `ui` ni `App`) | 70,8 % | **84,2 %** | 50,2 % | **70,7 %** |

### Por paquete

| Paquete | Líneas antes → después | Ramas antes → después | Comentario |
|---|---|---|---|
| `service` | 73,1 % → **87,5 %** | 59,6 % → **78,5 %** | Núcleo de las reglas de negocio |
| `dao.jdbc` | 73,1 % → **95,7 %** | 45,6 % → **68,6 %** | `TransaccionDAOImpl` pasa del 22 % al 100 %; `VideojuegoDAOImpl` del 43 % al 86 % |
| `security` | 81,8 % → **92,6 %** | 66,7 % → **89,1 %** | |
| `model` | 89,3 % → 92,8 % | 51,7 % → 64,3 % | |
| `persistence` | 61,7 % → 66,5 % | 40,0 % → 54,3 % | La parte de MySQL no se ejecuta en las pruebas (ver limitaciones) |
| `util` | 38,5 % → **100 %** | 16,7 % → **100 %** | |
| `service.ia` | 0 % → 21,7 % | 0 % → 68,8 % | Solo se prueba la configuración, no la llamada HTTP |
| `controller` | 0 % | 0 % | Interfaz JavaFX |
| `ui` | 0 % → 1,3 % | 0 % → 2,8 % | Interfaz JavaFX |

![Detalle del paquete service](img/jacoco-service.png)

*Detalle del paquete `service`: `IaService` pasa del 0 % al 94 % y `VencimientoService`, `CalculadoraImportes` y `ServicioBase` quedan al 100 %.*

### Interpretación y limitaciones

La cobertura indica **qué código se ha ejecutado**, no **qué se ha comprobado bien**. Por eso los números se leen junto a estas limitaciones:

1. **La interfaz (`controller`, `ui`) está al 0 %.** Es una decisión consciente: son ~930 líneas de JavaFX que delegan toda la lógica en los servicios. Probarlas exigiría TestFX y un entorno gráfico (propuesta descartada en el apartado 1.4). Se compensa con la verificación manual de la aplicación (capturas `login-perfiles.png` y `tienda-pablo.png`). Por eso se da una segunda cifra **sin la interfaz** (84,2 % de líneas), que es la que mide de verdad la lógica.
2. **`GeminiClient` está al 22 %.** La llamada HTTP real no se prueba: en las pruebas se sustituye por un mock. Se cubre lo que importa para la seguridad (sin clave o sin HTTPS no se llama), pero no los errores de red reales.
3. **La ruta de MySQL no se ejecuta.** Las pruebas usan H2 en modo MySQL, así que el pool de conexiones contra un MySQL real y el *fallback* de MySQL a H2 quedan sin cubrir. La construcción de la URL de MySQL sí se prueba aparte (`DatabaseConnectionTest`).
4. **Una línea cubierta no es una línea verificada.** Para medir si las pruebas **detectan** errores se hizo un experimento de mutación manual: se introdujeron 5 errores típicos en el código, uno cada vez, y las pruebas detectaron los 5 (detalle en el apartado 3.3).
5. **Ramas al 70,7 %.** Muchas de las ramas restantes son caminos defensivos (`if (rs.next())` en DAO, *catch* de errores improbables) cuyo coste de prueba supera su valor.
