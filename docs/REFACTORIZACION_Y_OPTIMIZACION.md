# Evidencias de refactorización y optimización

Apartados 3.5 y 3.6 del enunciado del Proyecto Integral II. Para cada intervención se documenta la situación inicial, el problema, lo que propuso la IA, lo que finalmente se aplicó y por qué es mejor.

Herramienta de IA usada en esta revisión: **Claude Code (Claude Opus 5.5)**, integrado en Antigravity IDE / VS Code. El código "antes" es el del commit `d0fa0eb`.

---

## REFACTORIZACIONES

### R-1. Código de conexión duplicado en los DAO y errores silenciados

**1. Situación inicial.** Cada método de cada DAO repetía el mismo bloque, unas 15 veces en total (`ClaveDigitalDAOImpl.updateEstado`):

```java
boolean closeConn = false;
Connection conn = externalConn;
try {
    if (conn == null || conn.isClosed()) {
        conn = DatabaseConnection.getConnection();
        closeConn = true;
    }
    try (PreparedStatement ps = conn.prepareStatement(sql)) {
        ps.setString(1, nuevoEstado.name());
        ps.setInt(2, claveId);
        return ps.executeUpdate() > 0;
    }
} catch (SQLException e) {
    System.err.println("[ClaveDigitalDAOImpl] Error en updateEstado: " + e.getMessage());
} finally {
    if (closeConn && conn != null) { try { conn.close(); } catch (SQLException ignored) {} }
}
return false;
```

**2. Problema.** Además de la duplicación había un **fallo grave**: el DAO capturaba la excepción y devolvía `false`, y el servicio no comprobaba el resultado. Si un `UPDATE` fallaba dentro de una compra, la transacción **seguía y hacía `commit()`**, lo que incumple el RNF-03 y el CL-05. El mismo patrón de `try / rollback / finally` se repetía también en cada servicio.

**3. Propuesta de la IA.** Separar las responsabilidades: (a) una clase base `JdbcDAO` con `consultarLista`, `consultarUno`, `actualizar` e `insertar`; (b) que los DAO **propaguen** la `SQLException` en lugar de ocultarla; (c) un `TransactionManager` con `lectura(...)` y `enTransaccion(...)` que centralice `setAutoCommit(false)`, `commit`, `rollback` y `close`; (d) envolver los errores en `DataAccessException`.
La IA también planteó una alternativa: guardar la conexión en un `ThreadLocal` para no tener que pasarla como parámetro, como hace Spring.

**4. Cambios aplicados.** Se aplicaron (a), (b), (c) y (d). **Se descartó la alternativa del `ThreadLocal`**: es menos explícita y más difícil de explicar y depurar. Se prefirió que cada DAO reciba la `Connection` como parámetro, porque así se ve claramente quién controla la transacción. Resultado (`ClaveDigitalDAOImpl.cambiarEstado`):

```java
return actualizar(conn, "UPDATE claves_digitales SET estado = ? WHERE id = ? AND estado = ?",
        nuevo, claveId, esperado) == 1;
```

Y en el servicio:

```java
return ejecutar(() -> enTransaccion(conn -> { ... }));
```

**5. Justificación.** Las implementaciones DAO pasan de ~1.180 a ~800 líneas, y eso que ahora tienen más métodos (biblioteca, métricas, auditoría). Cada método queda en 2-5 líneas de SQL. Un error de base de datos **siempre** provoca `rollback`, y el test `siFallaUnPasoSeDeshaceTodaLaCompra` lo demuestra. La regla "el servicio decide la transacción y el DAO solo ejecuta SQL" queda en un único sitio.

---

### R-2. Lógica de cobro duplicada en compra, alquiler y controlador

**1. Situación inicial.** `TiendaService.comprarVideojuego()` y `alquilarVideojuego()` repetían casi línea a línea el cálculo del descuento, los puntos, la búsqueda de la clave y el cambio de estado. `TiendaController` volvía a calcular el total por su cuenta para mostrarlo:

```java
// Repetido en comprarVideojuego(), alquilarVideojuego() y en el controlador
if (canjearPuntos && cliente.getPuntosFidelidad() >= PUNTOS_REQUERIDOS_CANJE) {
    total = subtotal.subtract(DESCUENTO_PUNTOS);
    if (total.compareTo(BigDecimal.ZERO) < 0) total = BigDecimal.ZERO;
    puntosUsados = PUNTOS_REQUERIDOS_CANJE;
}
int puntosGanados = total.intValue();
```

**2. Problema.** Había tres copias de la misma regla (RN-05). El controlador podía mostrar un total distinto del que luego se cobraba. Las prórrogas y reactivaciones **no cobraban ni sumaban puntos**, porque no reutilizaban ese código. Además, si el cliente tenía menos de 100 puntos y marcaba el canje, se ignoraba sin avisar.

**3. Propuesta de la IA.** Extraer una clase `CalculadoraImportes` sin estado ni acceso a la BBDD, que devuelva un `ImporteDTO` (subtotal, recargo, descuento, total, puntos canjeados y puntos ganados). Dividir los métodos largos del servicio en pasos con nombre: `cargarCliente`, `cargarJuegoActivo`, `comprobarNoDuplicado`, `obtenerClave`, `asignarClave` y `aplicarPuntos`.

**4. Cambios aplicados.** Se aceptó la propuesta. Además, el diálogo del controlador usa ahora `tiendaService.presupuestoCompra(...)`, que llama a la misma calculadora, y `BibliotecaService` la reutiliza para prórrogas y reactivaciones (CU-04 paso 6: "suma los puntos"). Las constantes de las reglas pasaron a `model/ReglasNegocio`.

```java
ImporteDTO importe = CalculadoraImportes.calcular(juego.getPrecioVenta(), BigDecimal.ZERO,
        canjearPuntos, cliente.getPuntosFidelidad());
```

**5. Justificación.** RN-05 se implementa una sola vez. Lo que ve el cliente en el diálogo coincide siempre con lo que se cobra. La calculadora se prueba sin base de datos (`CalculadoraImportesTest`, 7 tests). `comprar()` pasa de 80 a 25 líneas y se lee como el flujo del CU-06.

---

### R-3. Responsabilidades mezcladas (revocación, cola FIFO, configuración y navegación)

**1. Situación inicial.**
- `BibliotecaService` mezclaba la consulta de la biblioteca con el proceso automático de revocación.
- La lógica de la cola FIFO estaba escrita dos veces y de forma distinta en `BibliotecaService` y `AdminService`. **Ninguna de las dos asignaba la clave**: solo marcaban la reserva como COMPLETADA.

```java
// AdminService.cargarLoteClaves (antes)
for (Reserva r : reservas) {
    reservaDAO.actualizarEstado(r.getId(), EstadoReserva.COMPLETADA, conn); // ¡todas, y sin clave!
}
```

- `DatabaseConnection` e `IaService` cargaban cada uno el `.env` con el mismo código.
- Las rutas FXML y los tamaños de ventana estaban escritos a mano en cada controlador, con valores distintos para la misma pantalla.

**2. Problema.** RN-04 no se cumplía. Una misma regla estaba en dos sitios. Cualquier cambio de configuración o de navegación obligaba a tocar varias clases. Ninguna pantalla comprobaba el rol (RF-10).

**3. Propuesta de la IA.** Crear `VencimientoService` (solo caducidades), `AsignadorReservas` (RN-04 en un único método), `AppConfig` (configuración centralizada) y el enumerado `Vista` (FXML, título, tamaño y rol de cada pantalla), y que `ViewNavigator` compruebe el rol.

**4. Cambios aplicados.** Se aceptó la propuesta. Para RN-04 se eligió, junto con el autor, que la clave quede **apartada** para el primer cliente de la cola (`reservas.clave_digital_id`): no cuenta como stock público y el cliente decide si la compra o la alquila. Esto **descarta** la opción de asignarla automáticamente como compra o alquiler cobrando sin confirmación. También se movió la generación de códigos aleatorios del controlador a `AdminService`.

```java
// AsignadorReservas: la única implementación de RN-04
Optional<Reserva> primera = reservaDAO.findPrimeraEnEspera(conn, videojuegoId);
if (primera.isPresent() && reservaDAO.apartarClave(conn, primera.get().getId(), claveId)) { ... }
```

**5. Justificación.** Cada clase tiene una única responsabilidad, y la regla FIFO está en un solo sitio y probada (`loteNuevoAtiendePrimeroALaColaEnOrdenFifo`, `masDeTresDiasRevocaSancionaYApartaLaClaveParaLaCola`). El control de acceso por roles es ya efectivo. Cambiar el nombre del programa es tocar una constante.

---

## OPTIMIZACIONES

### O-1. Consulta N+1 al cargar el catálogo

**Problema detectado.** `VideojuegoDAOImpl.findAll()` hacía una consulta para los juegos y, **por cada juego**, otra consulta `COUNT(*)` de claves disponibles, cada una pidiendo una conexión nueva al pool:

```java
while (rs.next()) {
    Videojuego v = mapRow(rs);
    v.setClavesDisponibles(countClavesDisponibles(v.getId())); // 1 consulta + 1 conexión por juego
}
```

Con 7 juegos eran 8 consultas. Con un catálogo de 500 títulos serían 501 cada vez que se abre o se filtra la tienda, lo que pone en riesgo el RNF-02 (< 1 s).

**Propuesta de la IA.** Calcular el stock en la misma consulta. Propuso dos opciones: `LEFT JOIN ... GROUP BY` o una subconsulta correlacionada.

**Solución final.** Subconsulta correlacionada en un único `SELECT`. Además excluye las claves apartadas para reservas, que el código anterior no tenía en cuenta:

```sql
SELECT v.*, (SELECT COUNT(*) FROM claves_digitales c
              WHERE c.videojuego_id = v.id AND c.estado = 'DISPONIBLE'
                AND NOT EXISTS (SELECT 1 FROM reservas r
                                 WHERE r.clave_digital_id = c.id AND r.estado_reserva = 'PENDIENTE')) AS claves_disponibles
  FROM videojuegos v
```

Apoyada en el índice `idx_claves_juego_estado (videojuego_id, estado)`.

**Por qué es mejor.** Siempre es 1 consulta y 1 conexión, sea cual sea el tamaño del catálogo. Se descartó el `GROUP BY` porque obligaba a agrupar por todas las columnas, incluida `sinopsis` (TEXT), y la consulta era más difícil de leer, sin ventaja real a este tamaño.

---

### O-2. Consultas N+1 en "Mi Biblioteca" y en el historial

**Problema detectado.** `BibliotecaService.getBibliotecaCliente()` hacía 1 consulta de transacciones + 1 por cada transacción para sus líneas + 1 por cada línea para el videojuego (que a su vez contaba las claves) + 1 por cada alquiler para su detalle. Un cliente con 10 operaciones generaba **más de 40 consultas** cada vez que abría la biblioteca. El historial (`TransaccionDAO.findByCliente`) tenía el mismo patrón.

**Propuesta de la IA.** Un DAO de lectura específico (`BibliotecaDAO`) con **una consulta con JOIN** que devuelva directamente el `BibliotecaItemDTO`, y para el historial una consulta cabecera + líneas que se agrupan en memoria.

**Solución final.** Se aplicó tal cual. Se aprovechó para filtrar en SQL las licencias revocadas y las transacciones de prórroga, y para obtener el código de la clave comprada, que antes no se guardaba (ver cambio de modelo en el documento v2):

```sql
SELECT t.tipo, v.id, v.titulo, ..., ad.id AS alquiler_id, ad.fecha_limite, ad.estado_licencia,
       COALESCE(ca.codigo_activacion, cv.codigo_activacion) AS codigo_activacion
  FROM transacciones t
  JOIN lineas_transaccion l ON ...  JOIN videojuegos v ON ...
  LEFT JOIN alquiler_detalles ad ON ...  LEFT JOIN claves_digitales ca ON ...  LEFT JOIN claves_digitales cv ON ...
 WHERE t.cliente_id = ? AND (t.tipo = 'VENTA' OR ad.estado_licencia IN ('ACTIVO', 'SUSPENDIDO'))
```

**Por qué es mejor.** Pasa de 4N+1 consultas a **1** para la biblioteca y a **1** para el historial. El tiempo de carga deja de crecer con el número de operaciones del cliente, y el filtrado se hace en la base de datos, que es donde es más eficiente.

---

### O-3. Proceso de caducidades: un UPDATE por alquiler en cada apertura de la biblioteca

**Problema detectado.** `procesarVencimientosAutomatizados()` se ejecutaba cada vez que un cliente abría su biblioteca. Cargaba **todos** los alquileres vencidos de **todos** los clientes y, para cada uno, lanzaba un `UPDATE` con su propia conexión para marcarlo como SUSPENDIDO. Además, el filtro `fecha_limite < CURRENT_TIMESTAMP` no tenía índice.

**Propuesta de la IA.** (a) Suspender con **una sola sentencia** `UPDATE ... WHERE estado_licencia = 'ACTIVO' AND fecha_limite < ?`. (b) Cargar solo los que superan la cortesía (`fecha_limite < ahora − 3 días`) para revocarlos uno a uno, porque cada revocación implica varias tablas. (c) Crear el índice `idx_alquiler_estado_fecha (estado_licencia, fecha_limite)`. (d) Ejecutar además el proceso en un hilo en segundo plano cada 15 minutos, para que la revocación sea realmente desatendida.

**Solución final.** Se aplicaron (a), (b), (c) y (d). Cada revocación va en su **propia** transacción, de modo que un fallo en una no impide procesar las demás.

```java
int suspendidos = enTransaccion(conn -> alquilerDetalleDAO.suspenderVencidos(conn, ahora)); // 1 sentencia
List<AlquilerDetalle> paraRevocar = leer(conn -> alquilerDetalleDAO.findParaRevocar(conn, ahora.minusDays(3)));
```

**Por qué es mejor.** La suspensión pasa de N+1 sentencias a 1, y la consulta usa el índice en lugar de recorrer toda la tabla. La revocación ya no depende de que el cliente abra la aplicación (RF-07 "revocará automáticamente"). Se corrigió también un error de cálculo: antes se revocaba a los 4 días completos en vez de "más de 3 días".
