# 5. Registro de uso de la IA

**Herramienta:** Claude Code (modelo Claude Opus 5.5) integrado en el IDE Antigravity, con acceso al repositorio local y a la terminal. Para la auditoría de seguridad se lanzó un **subagente** de solo lectura sobre una copia del código.

**Normas seguidas en todas las interacciones:**

- No se compartió con la IA ningún `.env`, clave API, contraseña real ni dato personal real. Los únicos datos que vio son los de prueba del propio proyecto.
- Todas las pruebas se ejecutan contra H2 en memoria. Ninguna toca una base de datos con información real.
- Ningún resultado de la IA se aceptó sin comprobarlo. Las pruebas se ejecutaron siempre, y las afirmaciones de la documentación se contrastaron con el código y con los registros de ejecución.

## Registro

| Nº | Tarea | Objetivo | Resultado y decisión |
|---|---|---|---|
| 1 | Análisis del enunciado y del proyecto | Identificar las funcionalidades críticas y las reglas de negocio que probar | La IA propuso F1-F4 y la lista de reglas (apartado 1.2). **Aceptado.** Antes de empezar planteó al autor tres preguntas (credenciales por defecto, formato de entrega y flujo de Git), y el autor las decidió. |
| 2 | Casos de prueba adicionales (Bloque 1) | Encontrar casos límite y excepcionales no previstos | 10 propuestas: **6 aceptadas** (PEGI no oficial, comodines `LIKE`, concurrencia, fallo de BBDD a mitad del proceso, mensajes que filtran SQL, límites exactos) y **4 descartadas** (TestFX, API real de Gemini, horario de verano, rendimiento). Dos de las aceptadas destaparon los defectos D-01 y D-02. |
| 3 | Configuración de Maven | Integrar JUnit 5, Mockito, JaCoCo y SpotBugs | La IA detectó que Mockito necesita cargarse como agente Java desde el JDK 21 y lo resolvió con `maven-dependency-plugin`. También fijó `DB_URL` a H2 en memoria. **Aceptado**, tras comprobar que no quedaban avisos de carga dinámica de agentes. |
| 4 | Pruebas unitarias JUnit | Cubrir la lógica pura (importes, plazos, políticas) | 88 ejecuciones. Se revisó que cada aserción compruebe el valor exacto (mensaje, importe) y no solo que algo "falle". Los valores esperados se calcularon a mano a partir de las reglas, no copiando lo que devolvía el código. |
| 5 | Pruebas con Mockito | Aislar los servicios de la BBDD y de Gemini | 5 clases y 83 ejecuciones, con el ayudante `TransaccionesSimuladas` (`mockStatic`). **Decisión del autor:** no simular nada donde lo que hay que probar es el SQL (orden FIFO, rollback, `LIKE`). Esos casos van en las pruebas de integración. |
| 6 | Pruebas de integración | Recorrer servicio → DAO → SQL real | Ampliación de `ReglasNegocioIntegracionTest` (historial y métricas, presupuestos de renovación, SEC-01, SEC-02) y nueva `BusquedaCatalogoIntegracionTest`. **Aceptado.** |
| 7 | Ejecución contra el código original | Comprobar si las pruebas nuevas encuentran errores | 116 ejecuciones y 5 fallos, que corresponden a 2 defectos reales. |
| 8 | Depuración de D-01 (PEGI) | Analizar las causas sin modificar el código | La IA propuso dos hipótesis (criterio "más cercano" y desempate a la baja). **No se aceptó la más fácil** (cambiar el desempate): un experimento demostró que solo arreglaba 1 de los 3 casos. Se aplicó el redondeo hacia arriba. |
| 9 | Depuración de D-02 (`LIKE`) | Analizar y corregir la búsqueda | Causa confirmada en las pruebas. Se eligió `ESCAPE '!'` en lugar de `\`, porque la barra invertida se comporta distinto en MySQL y en H2. |
| 10 | Interpretación de JaCoCo | Explicar qué mide la cobertura y qué no | La IA propuso medir también la cobertura sin la interfaz y hacer un experimento de mutación para comprobar que las pruebas **detectan** errores. 6 de 6 mutantes detectados. **Aceptado.** Al revisar el informe clase por clase se añadieron pruebas donde la cobertura era insuficiente en código importante: historial y métricas (`TransaccionDAOImpl`, 22 %) y presupuestos de renovación (`BibliotecaService`, 0 %). |
| 11 | Análisis estático con SpotBugs + FindSecBugs | Revisar y clasificar los 90 avisos | 12 avisos (6 tipos) corregidos. Entre ellos, una posible caída real (`Math.abs(hashCode)`) y un error con el idioma turco, cada uno con su prueba. Los demás se justificaron uno a uno. **Revisión propia:** los 10 avisos de inyección SQL se comprobaron a mano llamada por llamada antes de marcarlos como falsos positivos. |
| 12 | Auditoría de seguridad | Detectar riesgos con evidencia, sin modificar archivos | Subagente de solo lectura sobre una copia sin secretos: **12 hallazgos**, todos con evidencia que existía en el código. Revisión en el apartado 4.4: la IA dio por correcto el defecto D-01 y no consideró D-02 un problema. |
| 13 | Corrección de SEC-01 | Quitar `admin/admin` sin perder la entrada con un clic | **Decisión del autor:** mantener los botones como perfiles guardados, al estilo de las cuentas recordadas de las redes sociales. La IA diseñó e implementó el sistema de tokens aleatorios (con solo su hash en la BBDD) y las contraseñas iniciales aleatorias o configurables. Se probó en la aplicación real. |
| 14 | Corrección de SEC-02, 03, 06, 07, 08, 09 y 10 | Aplicar las soluciones viables | Aplicadas con una prueba por corrección. Se adaptaron las soluciones desproporcionadas (TLS estricto por defecto, bloqueo de cuentas, backend REST) y se justificó cada caso. SEC-04, 05, 11 y 12 quedan aceptados y documentados. |
| 15 | Verificación manual de la aplicación | Comprobar que los cambios funcionan fuera de las pruebas | Se arrancó la aplicación con una BBDD H2 temporal. Se comprobaron los perfiles guardados, la entrada como cliente y la biblioteca sin errores, y se hicieron capturas. |
| 16 | Documentación | Redactar los informes, el README y este registro | La IA redactó los borradores y **se revisaron contra los datos**. Se corrigieron varias afirmaciones de los borradores: un recuento de pruebas con Mockito (48 → 81), un ejemplo del error con el idioma turco que no reproducía el fallo, una justificación del límite de la sinopsis que no se correspondía con los datos del catálogo, y la atribución a la IA de una alternativa que nunca propuso. |

## Valoración

**Dónde aportó más la IA:**

- **Volumen y sistematicidad:** pasar de 30 a 199 ejecuciones de prueba con casos límite que a mano se habrían pasado por alto. Los comodines de `LIKE` y el PEGI 17 encontraron defectos reales.
- **Conocimiento de herramientas:** configurar el agente de Mockito en JDK 21+, encadenarlo con JaCoCo y montar el filtro de exclusiones de SpotBugs.
- **Auditoría:** una revisión completa con evidencias en poco tiempo, sin ningún hallazgo inventado.

**Dónde hizo falta criterio humano:**

- **Reglas de negocio:** la IA dio por correcto el ajuste del PEGI "al más cercano". Que la edad mínima nunca puede rebajarse es una regla del dominio que había que conocer.
- **Primeras explicaciones:** la hipótesis más evidente de D-01 (el desempate) era incompleta. Solo un experimento lo demostró.
- **Proporcionalidad:** varias soluciones de la auditoría eran correctas en abstracto, pero no encajaban con el alcance del proyecto.
- **Decisiones de producto:** mantener la entrada con un clic fue decisión del autor. La IA la hizo segura, pero no la eligió.
- **Documentación:** la IA redacta con seguridad incluso cuando un dato es aproximado. Cada cifra y cada ejemplo de los informes se contrastó con el código y con los registros de ejecución.
