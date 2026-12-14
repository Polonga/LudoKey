# 3. Depuración y calidad del código (Bloque 3)

Las pruebas nuevas del Bloque 2 se ejecutaron primero **contra el código original**, sin corregir nada. De las 116 ejecuciones que había en ese momento, **5 fallaron**. Esos fallos corresponden a dos defectos reales, que se depuraron siguiendo el proceso del enunciado:

```
[ERROR]   BusquedaCatalogoIntegracionTest.elGuionBajoSeBuscaLiteralmente:85 expected: <[9]> but was: <[7, 5, 8, 4, 2, 3, 6, 1, 9]>
[ERROR]   BusquedaCatalogoIntegracionTest.elPorcentajeSeBuscaLiteralmente:78 expected: <[8]> but was: <[7, 5, 8, 4, 2, 3, 6, 1, 9]>
[ERROR]   IaServiceTest.pegiNoOficialNuncaSeRebajaPorDebajoDeLoIndicado:147 expected: <18> but was: <16>
[ERROR]   IaServiceTest.pegiNoOficialNuncaSeRebajaPorDebajoDeLoIndicado:147 expected: <7> but was: <3>
[ERROR]   IaServiceTest.pegiNoOficialNuncaSeRebajaPorDebajoDeLoIndicado:147 expected: <16> but was: <12>
[ERROR] Tests run: 116, Failures: 5, Errors: 0, Skipped: 0
[INFO] BUILD FAILURE
```

---

## 3.1 Defecto D-01: la ficha generada por IA rebaja la clasificación PEGI

### Paso 1. Reproducir el error

Al autocompletar una ficha, Gemini devuelve un JSON con la edad recomendada. Si no es una clasificación oficial (3, 7, 12, 16, 18), la aplicación la ajusta. El propio comentario del código usaba 17 como ejemplo:

```java
/** Si la IA devuelve un número que no es PEGI oficial (p. ej. 17) se ajusta al más cercano. */
static int pegiOficialMasCercano(int valor) {
    int mejor = ReglasNegocio.PEGI_VALIDOS[0];
    for (int p : ReglasNegocio.PEGI_VALIDOS) {
        if (Math.abs(p - valor) < Math.abs(mejor - valor)) {
            mejor = p;
        }
    }
    return mejor;
}
```

La prueba parametrizada `IaServiceTest.pegiNoOficialNuncaSeRebajaPorDebajoDeLoIndicado` (CP25) lo reproduce de forma determinista, sin llamar a Gemini: **17 → 16**, **13 → 12** y **4 → 3**.

**Impacto:** PEGI indica una **edad mínima**. Si la IA dice "a partir de 17 años" y la tienda publica PEGI 16, un juego para adultos se muestra como apto para menores de 17. Es un error de cumplimiento normativo, no solo estético.

### Paso 2. Recopilar el contexto y el mensaje de error

Antes de pedir ayuda a la IA se reunió todo lo necesario para analizar el fallo:

- **Mensajes de error** de la ejecución (los 3 casos que fallan):
  ```
  IaServiceTest.pegiNoOficialNuncaSeRebajaPorDebajoDeLoIndicado:147 expected: <7> but was: <3>
  IaServiceTest.pegiNoOficialNuncaSeRebajaPorDebajoDeLoIndicado:147 expected: <16> but was: <12>
  IaServiceTest.pegiNoOficialNuncaSeRebajaPorDebajoDeLoIndicado:147 expected: <18> but was: <16>
  ```
- **Dónde se usa el método:** `IaService.autocompletarFicha` lee la edad del JSON de Gemini (`int pegi = pegiOficialMasCercano(o.get("pegi").getAsInt());`) y la pone en el formulario de alta de juegos del administrador.
- **La regla de negocio:** solo existen las clasificaciones 3, 7, 12, 16 y 18 (`ReglasNegocio.PEGI_VALIDOS`), y cada una indica la edad **mínima** recomendada.
- **Datos de la prueba:** los 11 valores de entrada y los resultados esperados (apartado 2.3, P11).

No se compartió con la IA ninguna clave de Gemini ni ningún dato real: solo el método, la prueba y los mensajes.

### Paso 3. La IA analiza las posibles causas (sin modificar el código)

Se le dio a la IA ese contexto y se le pidió **solo** un análisis de causas, sin tocar ningún fichero. Propuso dos hipótesis:

| Hipótesis | Explicación de la IA |
|---|---|
| H1. Criterio equivocado | "Más cercano" es un criterio simétrico; para una edad mínima el ajuste solo puede ser hacia arriba. |
| H2. Desempate a la baja | Con `<` estricto, ante dos clasificaciones a la misma distancia (17 está a 1 de 16 y de 18) se queda la que se encontró primero, que es la menor. |

### Paso 4. Identificar y comprobar la causa real

No se aceptó la primera explicación sin más. Cada hipótesis se comprobó por separado:

- **H2 descartada como causa principal:** se hizo un experimento cambiando **solo** el desempate (`<` por `<=`, para que en empate gane la mayor). Con ese cambio el caso 17 se arreglaba, pero los otros dos seguían fallando:

  ```
  [ERROR]   IaServiceTest.pegiNoOficialNuncaSeRebajaPorDebajoDeLoIndicado:147 expected: <7> but was: <3>
  [ERROR]   IaServiceTest.pegiNoOficialNuncaSeRebajaPorDebajoDeLoIndicado:147 expected: <16> but was: <12>
  [ERROR] Tests run: 25, Failures: 2, Errors: 0, Skipped: 0
  ```

  4 y 13 no están en un empate: 3 está más cerca de 4 que 7, y 12 más cerca de 13 que 16. El experimento se deshizo después.
- **H1 confirmada:** el problema está en el criterio "más cercano" en sí. Corregir solo el desempate habría dejado el defecto a medias, y la prueba lo demostró.

### Paso 5. Solicitar una propuesta de corrección

Con la causa ya confirmada, se pidió a la IA una propuesta. Planteó elegir la **primera clasificación oficial mayor o igual** que el valor (redondeo hacia arriba): por encima de 18 queda en 18 y por debajo de 3, en 3. También propuso renombrar el método para que el nombre describa lo que hace. Se aceptó la propuesta. La alternativa de cambiar solo el desempate ya había quedado descartada en el paso 4.

### Paso 6. Aplicar la solución

[IaService.java](../../src/main/java/com/pablo/gamestore/service/IaService.java):

```java
/**
 * PEGI indica una edad MÍNIMA, así que el ajuste nunca puede rebajarla: se elige la
 * primera clasificación oficial mayor o igual que el valor (17 → 18, 13 → 16, 4 → 7).
 */
static int ajustarAPegiOficial(int valor) {
    for (int p : ReglasNegocio.PEGI_VALIDOS) {
        if (p >= valor) {
            return p;
        }
    }
    return ReglasNegocio.PEGI_VALIDOS.get(ReglasNegocio.PEGI_VALIDOS.size() - 1);
}
```

### Paso 7. Ejecutar de nuevo las pruebas

Las 11 combinaciones de la prueba parametrizada pasan: los oficiales no cambian, 0 y −5 → 3, 4 → 7, 13 → 16, 17 → 18 y 21 → 18. La batería completa también:

```
[INFO] Tests run: 116, Failures: 0, Errors: 0, Skipped: 0
```

La prueba queda en la batería como prueba de regresión. Además, en la auditoría del Bloque 4 la IA dio por correcto este mismo método ("se ajusta al PEGI más cercano"). Es un buen ejemplo de por qué sus conclusiones hay que contrastarlas con pruebas.

---

## 3.2 Defecto D-02: buscar `%` o `_` devuelve todo el catálogo

### Paso 1. Reproducir el error

El buscador (plan B cuando la IA no está disponible) mete el texto del usuario en un `LIKE`:

```java
sql.append(" AND (LOWER(v.titulo) LIKE ? OR LOWER(v.sinopsis) LIKE ? OR LOWER(v.genero) LIKE ?)");
String patron = "%" + texto.trim().toLowerCase() + "%";
```

La prueba de integración `BusquedaCatalogoIntegracionTest` crea un juego llamado "Completo al 100%" (id 8) y otro llamado "mod_kit" (id 9). Al buscar `%` se esperaba solo el 8 y se obtuvieron **los 9 juegos**; con `_` pasó lo mismo.

**Impacto:** resultados erróneos al buscar títulos que contienen esos caracteres ("100%", "mod_kit"), y un buscador que no hace caso al usuario. **No** es una inyección SQL: la consulta está parametrizada y el valor no puede salir del `LIKE`. Es un error funcional.

### Paso 2. Recopilar el contexto y el mensaje de error

- **Mensajes de error:**
  ```
  BusquedaCatalogoIntegracionTest.elPorcentajeSeBuscaLiteralmente:78 expected: <[8]> but was: <[7, 5, 8, 4, 2, 3, 6, 1, 9]>
  BusquedaCatalogoIntegracionTest.elGuionBajoSeBuscaLiteralmente:85 expected: <[9]> but was: <[7, 5, 8, 4, 2, 3, 6, 1, 9]>
  ```
- **Código implicado:** `VideojuegoDAOImpl.buscar` (fragmento del paso 1).
- **Datos de la prueba:** 9 juegos en la BBDD de prueba (los 7 de `data.sql` más "Completo al 100%" y "mod_kit") y las búsquedas `%`, `100%` y `_`.
- **Entorno:** las pruebas usan H2 en modo MySQL y la aplicación, MySQL 8. La corrección tenía que funcionar igual en los dos.

### Paso 3. La IA analiza las posibles causas (sin modificar el código)

La IA identificó que `%` y `_` son comodines de `LIKE` y que el parámetro de `PreparedStatement` los protege como **valor**, pero no impide que la BBDD los interprete **dentro del patrón**. Para escaparlos señaló un riesgo: la barra invertida (`\`), el escape habitual, no se comporta igual en MySQL que en H2.

### Paso 4. Identificar y comprobar la causa real

Se confirmó en las pruebas: el patrón generado para `%` era `%%%`, que en `LIKE` coincide con cualquier cadena. Se comprobó también el riesgo señalado: en MySQL la barra invertida ya tiene significado especial dentro de los literales de texto y en H2 no, así que con `\` el resultado dependería de la BBDD y las pruebas (H2) no garantizarían el comportamiento en producción (MySQL).

### Paso 5. Solicitar una propuesta de corrección

La IA propuso escapar `!`, `%` y `_` con un carácter de escape explícito y neutro (`!`), declarado con `ESCAPE '!'` en cada `LIKE`. Así funciona igual en MySQL y en H2. Además, se usa `toLowerCase(Locale.ROOT)` (lo pedía también SpotBugs, apartado 3.4).

### Paso 6. Aplicar la solución

[VideojuegoDAOImpl.java](../../src/main/java/com/pablo/gamestore/dao/jdbc/VideojuegoDAOImpl.java):

```java
sql.append(" AND (LOWER(v.titulo) LIKE ? ESCAPE '!' OR LOWER(v.sinopsis) LIKE ? ESCAPE '!'"
        + " OR LOWER(v.genero) LIKE ? ESCAPE '!')");
String patron = "%" + escaparLike(texto.trim().toLowerCase(Locale.ROOT)) + "%";
…
static String escaparLike(String texto) {
    return texto.replace("!", "!!").replace("%", "!%").replace("_", "!_");
}
```

### Paso 7. Ejecutar de nuevo las pruebas

Las 5 pruebas del buscador pasan, y con ellas toda la batería (`Tests run: 116, Failures: 0`). Se comprobó también que las búsquedas normales (sin comodines, sin distinguir mayúsculas, con filtros combinados) siguen funcionando.

---

## 3.3 ¿Detectan errores las pruebas? Experimento de mutación

Para comprobar que la batería no solo ejecuta código sino que **detecta** errores, se introdujeron a mano 6 errores típicos, uno cada vez, sobre una copia de seguridad del fichero. Después se restauró el original. M1 a M5 se ejecutaron con la batería de ese momento (186 ejecuciones). M6 se hizo después de añadir la prueba de presupuestos (apartado 2.7), con su clase de integración.

| Mutante | Cambio introducido | Pruebas que fallaron |
|---|---|---|
| M1 | RN-01: `>=` → `>` en el límite de 2 alquileres | 2: `TiendaServiceTest.maximoDosAlquileres`, `ReglasNegocioIntegracionTest.maximoDosAlquileresSimultaneos` |
| M2 | Cortesía: `> 0` → `>= 0` (revoca justo a las 72 h) | 1: `AlquilerDetalleTest.cortesiaDeTresDiasYRevocacionDespues` |
| M3 | Canje: `<` → `<=` (exige más de 100 puntos) | 2: `CalculadoraImportesTest.conExactamenteCienPuntosSePuedeCanjear`, `…elDescuentoNuncaDejaElTotalEnNegativo` |
| M4 | `exigirCliente` sin comprobar el id (reabre SEC-02) | 3: `SeguridadCorreccionesTest.exigirClienteCompruebaElId`, `TiendaServiceTest.noSePuedeComprarEnNombreDeOtroCliente`, prueba de integración |
| M5 | Sanción invertida (`!sancionar`) | 5: 3 en `VencimientoServiceTest` y 2 en `ReglasNegocioIntegracionTest` |
| M6 | El presupuesto de reactivación no suma el recargo por retraso | 1: `ReglasNegocioIntegracionTest.elPresupuestoQueVeElClienteCoincideConLoQueSeCobra` (`expected: <3.00> but was: <0.00>`) |

**6 de 6 mutantes detectados.** M2 y M3 son justo errores de límite (`<` frente a `<=`); los detectan las pruebas de valores límite que la IA propuso en el Bloque 1.

---

## 3.4 Análisis estático con SpotBugs + FindSecBugs

### Herramienta y configuración

**SpotBugs 4.10** (plugin de Maven) con el complemento de seguridad **FindSecBugs 1.14**, configurado con el máximo esfuerzo (`effort=Max`) y el umbral más bajo (`threshold=Low`) para ver todos los avisos.

```bash
mvn compile spotbugs:spotbugs     # informe en target/reports/spotbugs.html
mvn test spotbugs:check           # falla la build si aparece algún aviso nuevo
```

### Resultado inicial sobre el código original: 90 avisos

![SpotBugs sobre el código original](img/spotbugs-original.png)

*Informe HTML sobre la copia del código original. Muestra 89 avisos en vez de 90 porque esa copia se tomó con una línea de diferencia en un DTO y SpotBugs agrupa dos avisos que en la primera ejecución contaba por separado. El reparto por tipos es el mismo.*

| Tipo | Nº | Categoría | Decisión |
|---|---:|---|---|
| `RV_ABSOLUTE_VALUE_OF_HASHCODE` | 1 | Corrección (prioridad **alta**) | ✅ **Corregido** |
| `DCN_NULLPOINTER_EXCEPTION` | 1 | Estilo | ✅ **Corregido** |
| `MS_MUTABLE_ARRAY` | 1 | Código malicioso | ✅ **Corregido** |
| `NP_BOOLEAN_RETURN_NULL` | 1 | Mala práctica | ✅ **Corregido** |
| `SIC_INNER_SHOULD_BE_STATIC_ANON` | 1 | Rendimiento | ✅ **Corregido** |
| `DM_CONVERT_CASE` | 9 | Internacionalización | ✅ **7 corregidos**, 2 justificados |
| `EI_EXPOSE_REP` / `EI_EXPOSE_REP2` | 29 | Código malicioso | ⚖️ Falso positivo justificado |
| `UPM_UNCALLED_PRIVATE_METHOD` | 20 | Rendimiento | ⚖️ Falso positivo justificado |
| `SQL_INJECTION_JDBC` / `SQL_NONCONSTANT_STRING_PASSED_TO_EXECUTE` | 10 | Seguridad | ⚖️ Falso positivo justificado (revisado a mano) |
| `CRLF_INJECTION_LOGS` | 5 | Seguridad | ⚖️ Justificado |
| `EI_EXPOSE_STATIC_REP2` / `MS_EXPOSE_REP` | 4 | Código malicioso | ⚖️ Justificado |
| `USO_UNSAFE_STATIC_METHOD_SYNCHRONIZATION` | 3 | Seguridad | ⚖️ Justificado |
| `VA_FORMAT_STRING_USES_NEWLINE` | 2 | Mala práctica | ⚖️ Justificado |
| `IMPROPER_UNICODE`, `LI_LAZY_INIT_STATIC`, `THROWS_METHOD_THROWS_RUNTIMEEXCEPTION` | 3 | Varios | ⚖️ Justificado |

### Hallazgos corregidos (12 avisos de 6 tipos)

**1. `RV_ABSOLUTE_VALUE_OF_HASHCODE`: posible caída de la tienda** (`ui/Componentes`, prioridad alta)

```java
PORTADAS[Math.abs(genero.toLowerCase().hashCode()) % PORTADAS.length]
```

`Math.abs(Integer.MIN_VALUE)` sigue siendo negativo, así que si un género tiene ese `hashCode` el índice es negativo y la tienda cae con `ArrayIndexOutOfBoundsException`. **No es teórico:** la cadena `"polygenelubricants"` tiene justo ese `hashCode`, y un administrador puede escribir cualquier género. Se extrajo el cálculo a `indicePortada` con `Math.floorMod`, que siempre devuelve un valor en `[0, n)`. La prueba `ComponentesTest.generoConHashMinimo` usa esa cadena.

**2. `DM_CONVERT_CASE`: códigos de activación que cambian según el idioma del sistema** (7 corregidos)

`toUpperCase()` sin `Locale` usa el idioma del sistema operativo. En turco, `"i".toUpperCase()` es `"İ"` (I con punto). En un equipo configurado en turco, un lote con el código `mini-kit-iiii` se normalizaba a `MİNİ-KİT-İİİİ`, que no cumple el patrón `[A-Z0-9-]`, y **se rechazaba el lote entero**. En un equipo en español el mismo lote se aceptaba. Se usó `Locale.ROOT` en los usos que generan **identificadores o claves**: `AdminService` (2), `AuthService` (correo), `VideojuegoDAOImpl` (búsqueda) y los nombres de clases CSS en `BibliotecaController`, `Componentes` y `Notificacion`. La prueba `AdminServiceTest.codigosSeNormalizanIgualConElSistemaEnTurco` pone el sistema en turco y comprueba que se guarda `MINI-KIT-IIII`.

**Justificados (2):** en `AdminController` y `TiendaController` el texto pasado a mayúsculas es una **etiqueta visible**, que sí debe seguir el idioma del usuario.

**3. `MS_MUTABLE_ARRAY`: regla de negocio modificable desde fuera** (`model/ReglasNegocio`)

`public static final int[] PEGI_VALIDOS` es un array: `final` impide cambiar la referencia, pero no su contenido. Cualquier clase podía hacer `PEGI_VALIDOS[0] = 0`. Se cambió por `List.of(3, 7, 12, 16, 18)`, que es inmutable.

**4. `NP_BOOLEAN_RETURN_NULL`: `Boolean` con tres estados** (`service/VencimientoService`)

La lambda devolvía `null` ("otro proceso ya la cerró"), `true` o `false`. Un desempaquetado automático accidental lanzaría `NullPointerException`. Se sustituyó por un `enum Cierre { YA_CERRADA, DEVUELTA_A_TIENDA, APARTADA_PARA_RESERVA }`, que hace explícitos los tres casos. Lo cubre `VencimientoServiceTest.licenciaYaCerradaPorOtroProcesoSeIgnora`.

**5. `DCN_NULLPOINTER_EXCEPTION`: capturar `NullPointerException`** (`controller/AdminController.leerPrecio`)

Capturar NPE oculta errores de programación. Se sustituyó por una comprobación explícita de nulo antes de convertir.

**6. `SIC_INNER_SHOULD_BE_STATIC_ANON`** (`controller/AdminController`)

El `StringConverter` anónimo del combo PEGI guardaba una referencia al controlador que no necesitaba. Se convirtió en la clase anidada estática `ConversorPegi`.

### Falsos positivos justificados

No se marcó ningún aviso como falso positivo sin revisarlo a mano. Las exclusiones están en [spotbugs-exclude.xml](../../spotbugs-exclude.xml), **limitadas a la clase o paquete concreto** y cada una con su justificación en un comentario. Los más relevantes:

| Aviso | Por qué no es un problema real |
|---|---|
| `SQL_INJECTION_JDBC` en `JdbcDAO` (10) | `JdbcDAO` es la clase base que recibe el SQL de los DAO. Se revisaron **todas** las llamadas: el SQL son constantes o fragmentos fijos (`" AND v.genero = ?"`), y los valores del usuario van siempre como parámetros `?`. En `SchemaInitializer` el SQL sale de `schema.sql`, un recurso del propio jar. La auditoría del Bloque 4 llegó a la misma conclusión. |
| `EI_EXPOSE_REP2` en servicios (24) | Los servicios reciben sus DAO por constructor (inyección de dependencias, necesaria para Mockito). Guardar esa referencia es justo la intención. |
| `UPM_UNCALLED_PRIVATE_METHOD` en controladores (20) | Son métodos `@FXML private` que JavaFX invoca por reflexión desde el FXML. SpotBugs no lee el FXML. |
| `CRLF_INJECTION_LOGS` (5) | Los valores registrados son ids numéricos, rutas internas o mensajes propios, nunca texto libre del usuario. |
| `USO_UNSAFE_STATIC_METHOD_SYNCHRONIZATION` (3) | `DatabaseConnection` sincroniza a propósito la inicialización perezosa del pool, que ocurre una vez al arrancar. |
| `VA_FORMAT_STRING_USES_NEWLINE` (2) | El `\n` está dentro del *prompt* que se envía a Gemini, donde se quiere justo un salto de línea Unix, no `%n` (que en Windows sería `\r\n`). |

### Resultado final

![SpotBugs tras las correcciones](img/spotbugs-final.png)

*0 avisos. `mvn test spotbugs:check` termina con `BugInstance size is 0` y `BUILD SUCCESS`. Cualquier aviso nuevo hará fallar la build.*
