# 1. Estrategia de pruebas (Bloque 1)

## 1.1 Funcionalidades seleccionadas

Se eligieron las cuatro funcionalidades con más reglas de negocio o con más riesgo. Las tres primeras son las que mueven dinero, licencias o datos de acceso.

| Funcionalidad | Clases | Por qué |
|---|---|---|
| **F1. Registro e inicio de sesión** | `AuthService`, `PasswordPolicy`, `PasswordUtil` | Es la puerta de entrada. Un fallo permite suplantar cuentas o filtrar datos. |
| **F2. Compra, alquiler y renovación de licencias** | `TiendaService`, `BibliotecaService`, `CalculadoraImportes`, `AlquilerDetalle`, `VencimientoService` | Concentra casi todas las reglas de negocio (RN-01 a RN-06). Un error se traduce en cobros incorrectos o claves entregadas dos veces. |
| **F3. Funciones con IA** | `IaService`, `GeminiClient` | Depende de un servicio externo que puede fallar o devolver datos inventados. |
| **F4. Buscador por filtros** (plan B si falla la IA) | `VideojuegoDAOImpl.buscar` | Recibe texto libre del usuario y lo mete en una consulta SQL. |

## 1.2 Reglas de negocio y comportamiento esperado

| Regla | Comportamiento esperado |
|---|---|
| CL-03 / RF-05 | Usuario de 3 a 30 caracteres (`[A-Za-z0-9_.-]`). Correo con formato válido y de 100 caracteres como máximo. Usuario y correo únicos sin distinguir mayúsculas. No se puede usar el nombre de un administrador. |
| Política de contraseñas | De 8 a 64 caracteres, con mayúscula, minúscula, número y símbolo, y sin espacios. Se guarda solo el hash BCrypt. |
| Login | El mismo mensaje y el mismo tiempo de respuesta si falla el usuario o la contraseña. Nunca se muestran detalles internos. |
| RN-01 | Como máximo 2 alquileres vigentes (ACTIVO o SUSPENDIDO) por cliente. |
| RN-02 | Semanas de 7 días. Recargo de 1,50 € por cada día empezado de retraso. De 1 a 2 semanas por operación. Una sola extensión por alquiler, que se puede pedir solo en los 3 últimos días. |
| RN-03 | Pasadas más de 72 h desde el vencimiento: se revoca la licencia y se sanciona al cliente. Un cliente sancionado no puede alquilar. |
| RN-04 | Una clave que queda libre se aparta para el primer cliente de la cola de reservas (FIFO). |
| RN-05 | 1 punto por euro entero pagado. Al canjear 100 puntos se descuentan 5 €, y el total nunca queda negativo. |
| RN-06 | No se puede comprar ni alquilar un título del que ya se tiene una licencia vigente. |
| CL-01 | Si no hay claves libres, no se cobra nada y se ofrece la lista de espera. |
| CL-04 | Si la IA falla, tarda o responde algo no válido, la aplicación sigue funcionando (ficha manual o búsqueda por filtros) y no acepta datos inventados. |
| PEGI | Solo se admiten las clasificaciones oficiales 3, 7, 12, 16 y 18. |

## 1.3 Casos de prueba

Tipos: **P** = positiva · **N** = negativa · **L** = límite · **E** = situación excepcional · **O** = operación no permitida.
Origen: **Propio** = diseñado a partir de los requisitos · **IA** = propuesto por la IA y aceptado tras revisarlo (apartado 1.4).

| ID | Funcionalidad | Tipo | Entrada / situación | Resultado esperado | Prueba automatizada | Origen |
|---|---|---|---|---|---|---|
| CP01 | F1 Registro | P | Datos válidos con espacios y mayúsculas en el correo | Cliente registrado; correo en minúsculas; se guarda el hash, nunca la contraseña; sesión abierta | `AuthServiceTest.registroValidoGuardaHashYNormalizaElCorreo` | Propio |
| CP02 | F1 Registro | N | 5 correos mal formados (`a@b`, `dos@@correo.com`…) | Se rechaza sin consultar la BBDD | `AuthServiceTest.correoConFormatoInvalidoSeRechazaSinTocarLaBaseDeDatos` | Propio |
| CP03 | F1 Registro | L | Usuario nulo, vacío, en blanco, con espacios, de 2 o de 31 caracteres | Se rechaza el registro | `AuthServiceTest.usuarioVacioOFueraDeLimitesSeRechaza` | Propio |
| CP04 | F1 Registro | L | Usuario de 3 y de 30 caracteres | Se acepta | `AuthServiceTest.usuarioEnLosLimitesSeAcepta` | Propio |
| CP05 | F1 Registro | N | Correo ya registrado (con otras mayúsculas) | Se informa del error y no se inserta nada | `AuthServiceTest.correoDuplicadoNoInserta` | Propio |
| CP06 | F1 Registro | O | Registrarse como `admin` | Se rechaza | `AuthServiceTest.nombreDeAdministradorNoSePuedeUsar` | Propio |
| CP07 | F1 Contraseña | L | Contraseña de 7, 8, 64 y 65 caracteres | 7 y 65 se rechazan; 8 y 64 se aceptan | `PasswordPolicyTest.limiteDeLongitud`, `SeguridadCorreccionesTest.longitudMaximaDeLaContrasena` | Propio + IA |
| CP08 | F1 Login | N | Usuario inexistente frente a contraseña incorrecta | El mismo mensaje en los dos casos | `AuthServiceTest.loginNoPermiteEnumerarUsuarios` | IA |
| CP09 | F1 Login | E | La BBDD lanza una `SQLException` con SQL en el mensaje | Mensaje genérico, sin SQL ni nombres de tabla | `AuthServiceTest.errorDeBaseDeDatosNoExponeDetallesInternos` | IA |
| CP10 | F2 Compra | P | Compra con stock (juego de 19,99 €) | Se asigna la clave, el cliente recibe su código, se registra la venta y se suman 19 puntos | `TiendaServiceTest.compraCorrecta` | Propio |
| CP11 | F2 Compra | N | Sin claves libres | Error CL-01; no se cobra ni se suman puntos | `TiendaServiceTest.sinClavesNoSeCobra` | Propio |
| CP12 | F2 Compra | E | Otro cliente se lleva la última clave a la vez | Error claro; no se registra ningún cobro | `TiendaServiceTest.claveAsignadaAOtroALaVez` | IA |
| CP13 | F2 Alquiler | L | −1, 0, 3 y 52 semanas / 1 y 2 semanas | Las primeras se rechazan antes de tocar la BBDD; 1 y 2 se aceptan | `TiendaServiceTest.semanasFueraDeRangoNoLleganALaBaseDeDatos`, `CalculadoraImportesTest.lasSemanasEnLosLimitesSeAceptan` | Propio |
| CP14 | F2 Alquiler | N | Tercer alquiler simultáneo (RN-01) | Se rechaza | `TiendaServiceTest.maximoDosAlquileres`, `ReglasNegocioIntegracionTest.maximoDosAlquileresSimultaneos` | Propio |
| CP15 | F2 Canje | L | Canjear con 99 y con 100 puntos | Con 99 se rechaza; con 100 se descuentan 5 € | `CalculadoraImportesTest.noSePuedeCanjearSinPuntosSuficientes`, `CalculadoraImportesTest.conExactamenteCienPuntosSePuedeCanjear` | Propio |
| CP16 | F2 Reactivación | P | 2 semanas a 4,50 € + 4,50 € de recargo − 5 € de canje | Total de 8,50 € y 8 puntos ganados | `CalculadoraImportesTest.recargoYCanjeCombinados` | IA |
| CP17 | F2 Prórroga | L | 1 s antes de los 3 últimos días, justo 3 días antes y 1 s después de vencer | Solo se puede extender dentro de la ventana | `AlquilerDetalleTest.laVentanaDeExtensionSeAbreJustoTresDiasAntes` | IA |
| CP18 | F2 Cortesía | L | Justo 72 h y 72 h + 1 min de retraso | A las 72 h todavía se puede reactivar; después se revoca | `AlquilerDetalleTest.cortesiaDeTresDiasYRevocacionDespues` | Propio |
| CP19 | F2 Revocación | P | Más de 3 días vencido y con cola de espera | Se revoca, se sanciona y la clave se aparta para el primero de la cola | `VencimientoServiceTest.revocaSancionaYApartaLaClaveParaLaCola`, `ReglasNegocioIntegracionTest.masDeTresDiasRevocaSancionaYApartaLaClaveParaLaCola` | Propio |
| CP20 | F2 Revocación | E | La revocación de una licencia falla en la BBDD | Las demás licencias se procesan igualmente | `VencimientoServiceTest.unFalloEnUnaLicenciaNoDetieneLasDemas` | IA |
| CP21 | F2 Consulta | L | Cliente inexistente (id 404) | Mensaje "El cliente no existe."; sin excepción | `TiendaServiceTest.clienteInexistente` | Propio |
| CP22 | F2 Autorización | O | Con la sesión de un cliente, comprar a cargo de otro | Se rechaza y no se toca la BBDD | `TiendaServiceTest.noSePuedeComprarEnNombreDeOtroCliente`, `ReglasNegocioIntegracionTest.unClienteConSesionNoPuedeComprarNiVerLaBibliotecaDeOtro` | Auditoría (SEC-02) |
| CP23 | F3 IA | N | La IA devuelve ids que no existen o repetidos (`[7, 999, 1, 7, -3]`) | Solo se aceptan los juegos 7 y 1, en ese orden | `IaServiceTest.recomendarDescartaIdsInventadosYRepetidos` | Propio |
| CP24 | F3 IA | E | Respuesta que no es JSON, timeout o sin clave | Resultado vacío (plan B) sin excepción | `IaServiceTest.respuestaMalFormadaActivaElPlanB`, `IaServiceTest.sinRespuestaDeLaIaDevuelveVacio` | Propio |
| CP25 | F3 IA | L | La IA devuelve un PEGI no oficial: 4, 13, 17, 0, 21 | Nunca queda por debajo de lo indicado: 7, 16, 18, 3, 18 | `IaServiceTest.pegiNoOficialNuncaSeRebajaPorDebajoDeLoIndicado` | IA (**detectó D-01**) |
| CP26 | F4 Buscador | L | Buscar `%` o `_` | Solo los juegos que contienen ese carácter | `BusquedaCatalogoIntegracionTest.elPorcentajeSeBuscaLiteralmente`, `…elGuionBajoSeBuscaLiteralmente` | IA (**detectó D-02**) |
| CP27 | F4 Buscador | L | Género RPG con precio mínimo = precio máximo = 29,99 € | Aparece solo *The Witcher 3* (29,99 €): los límites son inclusivos | `BusquedaCatalogoIntegracionTest.filtrosCombinadosConLimitesIncluidos` | Propio |
| CP28 | F2 Compra | N | Comprar o alquilar un título del que el cliente ya tiene licencia (RN-06): juego de 29,99 € ya comprado | Se rechazan la segunda compra y el alquiler; el cliente conserva sus 29 puntos y una sola clave asignada | `ReglasNegocioIntegracionTest.compraAsignaClaveSumaPuntosYNoPermiteDuplicado` | Propio |
| CP29 | F2 Alquiler | O | El cliente sancionado `cliente_moroso` intenta alquilar | Se rechaza con un mensaje que cita RN-03 | `ReglasNegocioIntegracionTest.clienteSancionadoNoPuedeAlquilar` | Propio |
| CP30 | F2 Renovación | P | Presupuesto de prórroga (2 semanas a 4,50 € con canje) y de reactivación (30 h tarde) | El importe presupuestado (4,00 € y 7,50 €) es exactamente el que se cobra | `ReglasNegocioIntegracionTest.elPresupuestoQueVeElClienteCoincideConLoQueSeCobra` | Análisis de JaCoCo |

### Situaciones que pide el enunciado y casos que las cubren

| Situación | Casos |
|---|---|
| Entradas válidas e inválidas | CP01, CP02, CP10, CP23 |
| Campos vacíos o valores nulos | CP03 (usuario nulo, vacío y en blanco), CP24 (respuesta vacía de la IA) |
| Valores mínimos y máximos | CP04, CP07, CP13, CP15, CP17, CP18, CP25, CP27 |
| Datos duplicados | CP05 (correo), CP28 (licencia del mismo título), CP23 (ids repetidos de la IA) |
| Operaciones no permitidas | CP06 (registrarse como admin), CP22 (operar en la cuenta de otro), CP29 (cliente sancionado) |
| Situaciones excepcionales propias de la aplicación | CP09 (fallo de BBDD), CP12 (concurrencia), CP20 (fallo parcial en vencimientos), CP24 (IA sin respuesta) |

## 1.4 Casos propuestos por la IA y decisión tomada

Con los casos propios ya escritos, se pidió a la IA (Claude Code) que propusiera casos de prueba que se hubieran podido pasar por alto, leyendo el código de los servicios. Se revisaron uno a uno:

| Propuesta de la IA | Decisión | Motivo |
|---|---|---|
| Valores PEGI no oficiales que devuelva la IA (p. ej. 17) | ✅ Aceptada (CP25) | El propio comentario del código usaba 17 como ejemplo. La prueba encontró el defecto **D-01**. |
| Caracteres comodín de SQL (`%`, `_`) en el buscador | ✅ Aceptada (CP26) | Es texto libre del usuario dentro de un `LIKE`. Encontró el defecto **D-02**. |
| Concurrencia: la clave se asigna a otro cliente entre la consulta y el `UPDATE` | ✅ Aceptada (CP12) | Es justo lo que protege el `UPDATE … WHERE estado = 'DISPONIBLE'`. Con un mock se reproduce de forma determinista. |
| Fallo de la BBDD a mitad del proceso de vencimientos | ✅ Aceptada (CP20) | Solo se puede provocar con un mock; con una BBDD real no es reproducible. |
| Mensajes de error que filtren SQL | ✅ Aceptada (CP09) | Requisito de seguridad del Bloque 4. |
| Límites exactos de la ventana de extensión y de los 100 puntos | ✅ Aceptada (CP15, CP17) | Son los típicos errores de `<` frente a `<=`. Los experimentos de mutación lo confirmaron (M2, M3). |
| Pruebas de la interfaz JavaFX con TestFX | ❌ Descartada | Exigiría una dependencia y un entorno gráfico nuevos para probar código que solo delega en los servicios, que ya están probados. Se documenta como limitación de la cobertura. |
| Llamar a la API real de Gemini en las pruebas | ❌ Descartada | No es determinista, consume cuota y necesitaría una clave real (que no se debe compartir). Se simula con Mockito. |
| Fechas límite que coinciden con el cambio de hora (horario de verano) | ❌ Descartada por ahora | La app usa `LocalDateTime` sin zona horaria en todos los cálculos, así que el resultado sería coherente consigo mismo. Se anota como mejora futura. |
| Rendimiento con 10 000 juegos en el catálogo | ❌ Descartada | No es un requisito de esta entrega y una prueba de carga no aporta nada en H2 en memoria. |
