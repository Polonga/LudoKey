# LudoKey — Documento de Análisis y Diseño v2.0

**Proyecto Integral II - Software Requirements & Design Document**

> Versión Markdown del PDF `LudoKey - Documento de Análisis y Diseño v2.0.pdf`; ambos se generan del mismo contenido y dicen lo mismo.

Esta versión 2.0 conserva el contenido de la v1.0 y solo modifica lo que cambió al implementar la aplicación. Cada cambio va marcado en cursiva con *Cambio v2.0*, indicando qué cambia y el motivo por el que se aparta de la v1.0, y todos se resumen en el apartado 6.17. Los apartados 6.18 a 6.20 son nuevos: recogen el uso de la IA durante la implementación, las refactorizaciones y las optimizaciones.

## 6.1. Identificación del proyecto

- **Nombre del proyecto:** LudoKey. *Cambio v2.0: se fija el nombre del programa. Motivo: la v1.0 lo dejaba pendiente ("{Nombre del programa}") y la aplicación necesita uno para sus ventanas y su documentación.*
- **Autor:** Pablo Lozano
- **Descripción breve de la aplicación:** Sistema de escritorio para la gestión integral de catálogo, licencias digitales, ventas, alquileres y reservas en una plataforma de videojuegos, con asistencia de IA para la catalogación técnica y la recomendación semántica.
- **Versión del documento:** v2.0 (v1.0: análisis y diseño; v2.0: primera versión funcional)
- **Fecha de desarrollo:** 10/2026 - 01/2027

## 6.2.1. Descripción de la aplicación

LudoKey es una plataforma de escritorio para la gestión y distribución de licencias y claves digitales de videojuegos.

La aplicación permite administrar el inventario de códigos de activación mediante dos modalidades comerciales complementarias:

- **Adquisición definitiva:** Venta convencional del código digital con asignación permanente al usuario a precio completo.
- **Alquiler por licencia temporal:** Acceso al título por periodos tasados (por ejemplo, tarifas semanales de 5 €), activando un código con caducidad programada que expira automáticamente al concluir el plazo contratado a menos que el cliente tramite una prórroga o renovación.

La plataforma integra una tienda para explorar el catálogo, un área de "Mi Biblioteca" donde el jugador gestiona sus títulos y supervisa el tiempo restante de sus alquileres, y un módulo conectado a una API de Inteligencia Artificial que facilita tanto el autocompletado de fichas técnicas para el administrador como la recomendación semántica en lenguaje natural para el usuario.

## 6.2.2. Problema o necesidad

En el mercado digital actual, los jugadores acumulan cientos de videojuegos comprados a precio completo que sólo completan una vez y quedan abandonados en sus bibliotecas digitales, encareciendo el acceso al ocio. Paralelamente, los distribuidores y tiendas de claves digitales no disponen de mecanismos estandarizados para ofrecer modelos de acceso temporal flexible (alquiler por semanas), limitándose al esquema rígido de venta definitiva.

La gestión de claves temporales plantea retos operativos que no pueden resolverse de forma manual ni con hojas de cálculo:

1. **Control de vigencia y revocación:** Necesidad de registrar y monitorear fechas y horas exactas de caducidad de cada clave prestada, deshabilitando el acceso de forma desatendida cuando el cliente no abona la renovación semanal.
2. **Costes de gestión de catálogo:** La inclusión continua de lanzamientos digitales requiere catalogar sinopsis, géneros y clasificaciones de edad de forma ágil para no saturar al personal.
3. **Sobrecarga de opciones para el usuario:** En tiendas con miles de claves, los motores de búsqueda basados en texto exacto impiden asesorar a clientes que buscan experiencias por sensaciones o temáticas concretas (por ejemplo: "un RPG con protagonista femenina" o "un juego cooperativo corto")

LudoKey cubre esta necesidad ofreciendo una solución que centraliza el almacén de claves, automatiza el cálculo de tarifas por semanas de uso, revoca el acceso a las licencias vencidas e integra un buscador semántico por IA para orientar las decisiones de compra o alquiler.

## 6.2.3. Objetivos

- **Objetivo general:**
   - Desarrollar una aplicación de escritorio robusta en Java con persistencia relacional que centralice la gestión, distribución, venta y alquiler de licencias y claves digitales de videojuegos, asistida por capacidades de Inteligencia Artificial generativa.
- **Objetivos específicos:**
   - Automatizar la gestión del inventario de claves digitales en tiempo real, diferenciando entre códigos de compra permanente y licencias de activación temporal por periodos tasados.
   - Aplicar reglas de negocio automáticas para el cómputo de tarifas semanales, control de fechas de caducidad, revocación desatendida del acceso tras el vencimiento y asignación prioritaria de claves reservadas.
   - Implementar llamadas a una API externa de IA para autocompletar la ficha técnica de los videojuegos y ofrecer un motor de recomendaciones semánticas en lenguaje natural a partir del catálogo disponible.
   - Diseñar una arquitectura limpia por capas que desacople la interfaz, la lógica de negocio y el acceso a datos, facilitando el mantenimiento y la realización de pruebas automatizadas.
   - Diseñar una interfaz gráfica intuitiva en JavaFX que distinga con claridad la vista de tienda, el área de "Mi Biblioteca" y las herramientas exclusivas del administrador.

## 6.2.4. Usuarios objetivo

- **Usuario / Cliente:** Jugador que utiliza la aplicación para explorar el catálogo digital de videojuegos. Puede realizar búsquedas semánticas mediante IA, adquirir claves para propiedad definitiva, contratar alquileres temporales por semanas, consultar las fechas de caducidad de sus accesos activos desde su sección "Mi Biblioteca" y acceder a su historial de compras y puntos de fidelidad. No tiene permisos para alterar precios, inventario ni configuraciones del sistema.
- **Administrador / Gestor:** Responsable de la plataforma con privilegios de gestión total sobre la aplicación. Cuenta con paneles y controles específicos en la interfaz gráfica (invisibles para el usuario común) para dar de alta títulos, cargar paquetes de claves digitales, modificar precios de venta y tarifas semanales de alquiler, supervisar métricas de ingresos y administrar las cuentas registradas, incluido levantar la restricción de una cuenta sancionada por impago. *Cambio v2.0: se añade que el administrador levanta la restricción por impago. Motivo: RN-03 restringe la cuenta, pero la v1.0 no decía quién la regulariza, así que un cliente sancionado quedaría bloqueado para siempre. Se asigna al administrador porque la v1.0 ya le encarga "administrar las cuentas registradas".*

## 6.3.1. Dentro del alcance

- Autenticación y registro local de usuarios (Clientes) y administradores mediante contraseñas cifradas con algoritmo de hashing seguro. En el autorregistro se exige una contraseña fuerte (mínimo 8 caracteres, con mayúscula, minúscula, número y símbolo). *Cambio v2.0: se exige una contraseña fuerte en el autorregistro, y la cuenta de administrador se crea con los datos iniciales (el alta de nuevos administradores desde la interfaz queda pendiente). Motivo: RNF-01 protege cómo se guarda la contraseña, pero no impide elegir una que se adivine fácilmente. RF-05 solo define el autorregistro de clientes y ningún caso de uso da de alta administradores, por lo que se priorizó el resto.*
- Gestión completa del catálogo de videojuegos (alta, modificación, consulta y baja lógica) por parte del administrador.
- Gestión del inventario de claves digitales ficticias, permitiendo la carga de lotes de códigos y controlando su estado (disponible, asignada de forma permanente o en alquiler temporal).
- Módulo de Tienda: catálogo visual interactivo para la compra definitiva de títulos o la contratación de licencias temporales por semanas.
- Módulo "Mi Biblioteca": panel personal del cliente donde visualiza los juegos adquiridos, supervisa el tiempo restante de sus alquileres activos mediante contadores y tramita extensiones/renovaciones semanales.
- Control automatizado de caducidad: revocación desatendida del acceso al videojuego al expirar el periodo de alquiler contratado sin renovación.
- Sistema de reservas: registro de solicitudes en lista de espera cuando un título agota su stock de claves, con asignación prioritaria automática al ingresar nuevos códigos.
- Asistencia de Inteligencia Artificial mediante API externa:
   - Autocompletado de la ficha técnica de videojuegos (sinopsis, género y clasificación PEGI) a partir del título para el administrador.
   - Buscador semántico en lenguaje natural que recomienda títulos del catálogo a partir de preferencias descriptivas del cliente.

## 6.3.2. Fuera del alcance

- Integración con pasarelas de pago telemático reales (los cobros se registran de forma simulada mediante confirmación directa). *Cambio v2.0: se implementa solo la confirmación directa. Motivo: la v1.0 dejaba abiertas dos opciones (confirmación directa o saldo virtual ficticio); la confirmación directa basta para simular el cobro y no obliga a gestionar recargas de saldo, que ningún requisito pide.*
- Descarga, instalación o ejecución de archivos binarios ejecutables de los videojuegos reales (la aplicación valida y custodia la licencia/acceso, no actúa como cliente de descarga de datos masivos).
- Sincronización o vinculación de cuentas con plataformas externas reales (Steam, Epic Games Store, GOG).
- Tienda web accesible por navegador o sincronización multitienda en la nube (el sistema funcionará como aplicación de escritorio local monousuario/cliente-servidor local).
- Asistente conversacional de chat abierto (chatbot flotante con memoria continua de diálogo).

## 6.4. Requisitos funcionales

- **RF-01 - Gestión de catálogo de videojuegos:** El sistema permitirá al administrador dar de alta, consultar, modificar y dar de baja lógica títulos en el catálogo, definiendo título, género, clasificación PEGI, precio de compra definitiva y tarifa de alquiler semanal.
- **RF-02 - Gestión del almacén de claves digitales:** El sistema permitirá al administrador cargar y custodiar lotes de claves de activación internas, gestionando de forma automática su estado (disponible, asignada en propiedad o en alquiler temporal).
- **RF-03 - Autocompletado de fichas técnicas con IA:** El sistema permitirá al administrador consultar una API externa de IA para autocompletar la sinopsis comercial, el género principal y la edad recomendada (PEGI) a partir del título del videojuego introducido.
- **RF-04 - Búsqueda semántica con IA:** El sistema permitirá a los clientes realizar consultas en lenguaje natural (ej. "juego de rol por turnos relajante") para que la IA filtre y recomiende los títulos más afines del catálogo disponible.
- **RF-05 - Registro y gestión de usuarios:** El sistema permitirá el autorregistro e inicio de sesión de clientes, almacenando sus credenciales cifradas, datos de contacto, saldo/puntos acumulados y estado de cuenta.
- **RF-06 - Adquisición permanente de licencias:** El sistema permitirá al cliente procesar la compra definitiva de un videojuego, asignándole una clave única de inventario y vinculando el título a su biblioteca personal de forma permanente. *Cambio v2.0: la compra guarda qué clave concreta se entregó. Motivo: RF-06 asigna "una clave única", pero el modelo de datos de la v1.0 no guardaba cuál, así que el cliente no podría volver a consultar su código en "Mi Biblioteca" (ver 6.10).*
- **RF-07 - Contratación y revocación de alquileres temporales:** El sistema permitirá al cliente alquilar un videojuego por semanas tasadas (1 o 2 semanas por contratación). La plataforma calculará la fecha de vencimiento, habilitará el acceso temporal en su biblioteca y revocará automáticamente el permiso si el usuario no abona una renovación al concluir el plazo. *Cambio v2.0: cada contratación es de 1 o 2 semanas. Motivo: la v1.0 no ponía límite y un alquiler muy largo bloquearía la clave, anulando la rotación que persigue RN-01 (ver RN-07).*
- **RF-08 - Panel "Mi Biblioteca":** El sistema dispondrá de un espacio personal para el cliente donde visualizará todos sus títulos disponibles, identificando si son de propiedad definitiva o alquiler temporal, mostrando en estos últimos un contador de días restantes y la opción de extender el alquiler (una sola vez, en los 3 últimos días). *Cambio v2.0: la extensión se limita a una vez y a los 3 últimos días. Motivo: sin límite, las prórrogas encadenadas convertían el alquiler en una compra encubierta y anulaban la rotación de claves de RN-01 (ver RN-07).*
- **RF-09 - Gestión de cola de reservas:** El sistema permitirá a los clientes apuntarse a una lista de espera cuando un título no disponga de claves libres, asignando automáticamente la licencia al primer usuario en cola en cuanto el administrador reponga existencias.
- **RF-10 - Control de acceso y roles:** El sistema restringirá el acceso a las funciones de administración (gestión de stock de claves, alta de títulos y métricas globales) según el rol autenticado (Cliente o Administrador).

## 6.5. Requisitos no funcionales

- **RNF-01 - Seguridad en credenciales:** Las contraseñas de las cuentas de usuario y administradores nunca se almacenarán en texto claro en la base de datos; deberán procesarse mediante un algoritmo de hashing robusto unidireccional con salting (como BCrypt).
- **RNF-02 - Rendimiento y tiempo de respuesta:** Las consultas de catálogo, filtrado de biblioteca local y comprobación de claves deberán completarse y representarse en la interfaz gráfica en menos de 1 segundo en condiciones normales de funcionamiento local.
- **RNF-03 - Integridad transaccional (ACID):** Todas las operaciones compuestas que involucren cambios en múltiples registros (por ejemplo, registrar una transacción de compra, cambiar el estado de una clave a 'asignada' y vincular el juego a la biblioteca del cliente) deberán ejecutarse bajo una transacción atómica mediante JDBC para evitar estados inconsistentes o pérdida de claves.
- **RNF-04 - Mantenibilidad y arquitectura desacoplada:** El código fuente se estructurará siguiendo una arquitectura en capas estricta (Presentación JavaFX, Lógica de Negocio/Servicios y Persistencia DAO), garantizando que las reglas de negocio sean independientes de la interfaz gráfica y faciliten la implementación de pruebas automatizadas.
- **RNF-05 - Tolerancia a fallos en servicios externos (IA):** Las llamadas HTTP a la API externa de IA se ejecutarán de forma asíncrona o con un tiempo de espera límite (timeout máximo de 4 segundos). Si el servicio no responde o se pierde la conexión a internet, la aplicación capturará la excepción sin bloquear la interfaz: en la catalogación permitirá el alta manual de datos y en la tienda ofrecerá el filtrado estándar por texto y género.
- **RNF-06 - Usabilidad y claridad visual:** La interfaz de usuario deberá ofrecer retroalimentación visual inmediata sobre el estado de las licencias en "Mi Biblioteca", mostrando de forma intuitiva los días restantes de los alquileres activos mediante etiquetas o barras de estado diferenciadas por color.

## 6.6. Reglas de negocio

- **RN-01 (Límite de licencias temporales simultáneas):** Un usuario no podrá mantener activos más de 2 alquileres temporales al mismo tiempo, garantizando la rotación del inventario de claves entre los miembros de la plataforma. Cuentan para el límite los alquileres activos y los suspendidos. *Cambio v2.0: se concreta que el alquiler suspendido cuenta para el límite. Motivo: la v1.0 hablaba de "alquileres activos" sin aclarar los suspendidos; un alquiler suspendido conserva su clave durante la cortesía, y si no contara un cliente podría acumular claves bloqueadas.*
- **RN-02 (Cómputo, suspensión de acceso y recargo por demora):** Los alquileres se computan en periodos semanales exactos (7 días naturales). Al cumplirse la fecha límite sin haber abonado la prórroga, el acceso al juego queda automáticamente suspendido en "Mi Biblioteca". Si el usuario solicita reactivar la licencia dentro del periodo de cortesía posterior al vencimiento, se le aplicará un recargo por mora de 1,50 € por cada día natural transcurrido fuera de plazo adicional a la cuota semanal. *Cambio v2.0: se concreta que cada día de retraso empezado cuenta como uno (1 hora tarde = 1 día) y que el nuevo periodo empieza en el momento de reactivar. Motivo: la v1.0 habla de "días naturales" sin decir cómo contar un día incompleto ni desde cuándo corre la nueva semana; hacía falta una regla exacta para calcular el recargo, y empezar al reactivar evita cobrar días en los que el cliente no tuvo acceso.*
- **RN-03 (Bloqueo y liberación de clave por impago prolongado):** Si transcurren más de 3 días naturales (72 horas) en estado de suspensión por retraso sin que el usuario liquide la tarifa de reactivación y sus recargos, la clave digital se desvincula de su cuenta, vuelve a estar disponible para el público o para la cola de reservas, y la cuenta del cliente queda temporalmente restringida para tramitar nuevos alquileres hasta que el administrador la regulariza. *Cambio v2.0: se añade cómo termina la restricción. Motivo: la v1.0 la llama "temporal" pero no decía cuándo acaba; se levanta desde el panel del administrador (ver 6.2.4).*
- **RN-04 (Prioridad estricta en cola de reservas):** Al liberarse una clave (por caducidad de alquiler) o al ingresar un nuevo lote por parte del administrador, la clave se asignará automáticamente al primer cliente en espera según orden de solicitud (FIFO), bloqueando su compra al público general. La clave queda apartada para ese cliente, que decide si la compra o la alquila desde la tienda; no se le cobra nada sin su confirmación. *Cambio v2.0: se concreta que la clave se aparta sin cobrar. Motivo: la v1.0 dice que la clave "se asignará automáticamente", pero no si eso es una compra o un alquiler ni si se cobra; cobrar sin la confirmación del cliente no sería correcto, así que se le reserva la clave y él decide.*
- **RN-05 (Canje de puntos de fidelización):** Por cada compra definitiva o alquiler realizado, el usuario acumulará puntos (1 punto por cada euro gastado). Al alcanzar 100 puntos, podrá canjearlos por un descuento directo de 5,00 € aplicable a cualquier transacción dentro de la tienda. *Cambio v2.0: se concreta que los puntos también se ganan y canjean en las extensiones, que se cuentan euros enteros (29,99 € = 29 puntos) y que el total nunca baja de 0 €. Motivo: la v1.0 dice "cualquier transacción" y "1 punto por cada euro" sin precisar estos casos, y un descuento de 5 € sobre un alquiler de 3 € daría un total negativo.*
- **RN-06 (Restricción de duplicidad en biblioteca):** Un usuario no podrá adquirir ni alquilar un videojuego si ya posee una licencia activa (permanente o temporal) de ese mismo título en su biblioteca personal.
- **RN-07 (Límite de extensiones):** Cada alquiler se contrata por 1 o 2 semanas y se puede extender una sola vez, de 1 o 2 semanas, cuando le quedan 3 días o menos para caducar. La reactivación con recargo cuenta como esa única extensión. Si el alquiler vence después de haberla usado, termina: la clave se libera (para la cola o la tienda) sin periodo de cortesía y sin sancionar al cliente. *Cambio v2.0: regla nueva. Motivo: en las pruebas se podía alargar un alquiler sin límite encadenando prórrogas (se llegó a 426 días), lo que anulaba la rotación de claves que persigue RN-01 y el alquiler "por semanas tasadas" de RF-07.*

## 6.9. Casos límite y situaciones excepcionales

- **CL-01 (Intento de compra o alquiler sin claves disponibles):** El sistema deshabilitará los botones de adquisición/alquiler en la interfaz y validará en la capa de negocio que existan claves en estado 'DISPONIBLE' antes de procesar la operación, ofreciendo en su lugar el botón de acceso a la cola de reservas.
- **CL-02 (Solicitud de prórroga fuera del plazo de cortesía o doble cobro):** Control de estado para impedir que un usuario renueve un alquiler pasados los 3 días de gracia tras el vencimiento (cuando la clave ya ha sido revocada y liberada), así como el bloqueo temporal del botón de pago tras el primer clic para evitar cobros o extensiones duplicadas. Además, la base de datos solo aplica la extensión si la licencia sigue en el estado esperado y no ha usado ya su extensión. *Cambio v2.0: se añade la comprobación en la base de datos. Motivo: el bloqueo del botón de la v1.0 solo protege la pantalla; dos peticiones casi simultáneas podrían aplicar y cobrar la extensión dos veces.*
- **CL-03 (Duplicidad de cuentas o claves digitales):** El sistema validará mediante lógica de formulario y restricciones SQL (UNIQUE) que no puedan registrarse dos usuarios con el mismo correo electrónico o nombre de usuario, ni inyectarse en el inventario dos claves de activación con el mismo código alfanumérico. Si un lote contiene algún código repetido, no se guarda ninguno. *Cambio v2.0: se concreta que la carga de un lote es "todo o nada". Motivo: la v1.0 no decía qué hacer con el resto del lote si un código está repetido; guardar solo una parte obligaría al administrador a averiguar qué códigos entraron.*
- **CL-04 (Pérdida de conectividad o fallo en la API de IA):** Se establecerá un tiempo de espera máximo (timeout de 4 segundos). Si la API externa no responde o no hay conexión a internet, se capturará la excepción (IOException / HttpTimeoutException), mostrando un aviso no intrusivo: al administrador se le habilitará la edición manual de la ficha y al cliente se le redirigirá al buscador tradicional por filtros de texto y género.
- **CL-05 (Cierre inesperado durante la asignación de licencias):** El manejo de transacciones JDBC mediante setAutoCommit(false), commit() y rollback() garantizará que, si el programa se cierra o falla a mitad de una compra o alquiler, no queden claves bloqueadas en el limbo ni cobros registrados sin su correspondiente licencia en "Mi Biblioteca".

## 6.7.1. Actores del sistema

- **Cliente (Usuario):** Jugador registrado que accede a la plataforma para explorar el catálogo digital, realizar búsquedas semánticas asistidas por IA, comprar licencias permanentes, contratar alquileres semanales, gestionar sus accesos desde el panel "Mi Biblioteca" (renovaciones o pagos de recargos por demora) y apuntarse a colas de reserva cuando un título agota sus claves.
- **Administrador:** Responsable de la plataforma con acceso a las funciones de gestión interna. Posee privilegios para dar de alta y editar videojuegos apoyándose en el autocompletado por IA, cargar lotes de claves digitales ficticias en el inventario, fijar precios de venta y tarifas semanales, y auditar las transacciones globales.

## 6.7.2. Tabla general de casos de uso

| ID | Caso de uso | Actor principal | Descripción |
| --- | --- | --- | --- |
| CU-01 | Iniciar sesión / Registro | Cliente / Administrador | Valida las credenciales cifradas del usuario y carga la interfaz correspondiente a su rol. |
| CU-02 | Catalogar videojuego con IA y cargar claves | Administrador | Da de alta un título autocompletando su ficha técnica mediante la API de IA e inyecta un lote de claves digitales en el almacén. |
| CU-03 | Contratar alquiler temporal | Cliente | Procesa el alquiler por semanas de un videojuego, asignando una clave temporal con fecha de caducidad a "Mi Biblioteca". |
| CU-04 | Prorrogar o reactivar alquiler en Biblioteca | Cliente | Extiende las semanas de una licencia activa o reactiva un alquiler vencido en plazo de cortesía (una sola vez por alquiler, RN-07). *Cambio v2.0: una sola vez por alquiler. Motivo: evitar alquileres sin límite (RN-07).* |
| CU-05 | Reservar título sin claves disponibles | Cliente | Inscribe al usuario en la cola de espera (FIFO) de un juego agotado para asignarle la primera clave que quede libre. |
| CU-06 | Comprar licencia permanente | Cliente | Efectúa la adquisición definitiva de un videojuego, descontando una clave del stock, vinculándola para siempre a su biblioteca y sumando puntos. |
| CU-07 | Buscar juegos con IA semántica | Cliente | Envía una descripción en lenguaje natural a la API de IA para recibir recomendaciones personalizadas del catálogo. |

## 6.8. Especificación detallada de casos de uso

### CU-03: Contratar alquiler temporal

- **Actor principal:** Cliente (Usuario registrado)
- **Objetivo:** Formalizar el alquiler temporal de un videojuego por semanas tasadas, asignando una clave digital activa al panel "Mi Biblioteca" del usuario.
- **Precondiciones:**
   - El cliente ha iniciado sesión en la plataforma.
   - El videojuego existe en el catálogo activo y cuenta con al menos una clave digital en estado "DISPONIBLE".
- **Flujo principal:**
   1. El cliente explora el catálogo de la tienda y selecciona un videojuego.
   2. El cliente elige la modalidad "Alquilar por semanas" e indica el número de semanas deseadas (1 o 2). *Cambio v2.0: se limita a 1 o 2 semanas. Motivo: contratar muchas semanas de golpe bloquearía la clave y anularía la rotación de RN-01 (ver RN-07).*
   3. El sistema verifica en tiempo real que el cliente no supere el límite de 2 alquileres activos simultáneos (RN-01), que no posea ya ese título en su biblioteca (RN-06) y que su cuenta no esté bloqueada por impagos previos (RN-03).
   4. El sistema comprueba en la base de datos la disponibilidad de claves libres en el inventario digital para ese título.
   5. El sistema calcula la fecha y hora exacta de vencimiento (bloques de 7 días naturales por semana) y muestra el importe total de la operación (aplicando descuento por puntos si el usuario decide canjearlos según RN-05).
   6. El cliente confirma la transacción de alquiler.
   7. El sistema ejecuta una transacción atómica: asigna una clave digital cambiándola a estado "EN_ALQUILER", registra la operación comercial, vincula el título a la sección "Mi Biblioteca" con su contador de tiempo activo y suma los puntos de fidelidad correspondientes.
- **Flujos alternativos:**
   - **FA-01 (Cancelación por el usuario):** El cliente cancela la operación en la ventana de confirmación antes de procesar el cobro; el sistema descarta el proceso y no altera el estado de ninguna clave.
- **Excepciones:**
   - **E-01 (Cupo de alquileres excedido, título duplicado o cuenta restringida):** El sistema muestra un aviso en pantalla indicando que el usuario ya tiene 2 alquileres activos, ya posee el juego o tiene una restricción por mora; la operación queda bloqueada.
   - **E-02 (Sin claves disponibles en inventario):** El sistema notifica que todas las licencias del título están ocupadas y habilita el botón para inscribirse en la cola de reservas (CU-05).
   - **E-03 (Error de persistencia en base de datos):** Si ocurre un fallo SQL durante el registro, se ejecuta un rollback automático para garantizar que la clave siga disponible y no se genere un cargo fantasma.
- **Postcondiciones:**
   - Una clave digital del inventario pasa de "DISPONIBLE" a "EN_ALQUILER".
   - El videojuego aparece habilitado en "Mi Biblioteca" del cliente con la fecha límite de caducidad programada.

### CU-04: Prorrogar o reactivar alquiler en Biblioteca (y revocación por vencimiento)

- **Actor principal:** Cliente (y Sistema de forma automatizada al comprobar vencimientos).
- **Objetivo:** Extender la vigencia de una licencia temporal activa, reactivar una licencia suspendida abonando el recargo por demora dentro del plazo de cortesía, o revocar definitivamente la clave si se supera el límite de impago.
- **Precondiciones:**
   - El cliente está autenticado en la aplicación.
   - Existe un registro de alquiler asociado al cliente en su sección "Mi Biblioteca" (en estado "ACTIVO" o "SUSPENDIDO").
   - El alquiler no ha usado todavía su única extensión (RN-07). *Cambio v2.0: precondición nueva. Motivo: RN-07 permite una sola extensión por alquiler.*
- **Flujo principal (Prórroga dentro de plazo):**
   1. El cliente accede a su panel "Mi Biblioteca", donde visualiza sus juegos alquilados y el contador de días restantes.
   2. El cliente selecciona un título cuyo alquiler sigue en vigor (demora = 0 días) y al que le quedan 3 días o menos, y pulsa en "Extender alquiler". Antes de ese momento el botón indica desde qué fecha estará disponible. *Cambio v2.0: se añade la ventana de los 3 últimos días. Motivo: si se pudiera extender en cualquier momento, el cliente alargaría el alquiler desde el primer día (RN-07); indicar la fecha evita que el botón parezca averiado.*
   3. El cliente selecciona la cantidad de semanas adicionales que desea contratar (1 o 2). *Cambio v2.0: se limita a 1 o 2 semanas. Motivo: mismo límite que la contratación inicial (RN-07).*
   4. El sistema calcula la nueva fecha de caducidad sumando 7 días naturales por cada semana contratada a la fecha límite actual y muestra el importe estándar sin recargos.
   5. El cliente confirma el abono de la renovación.
   6. El sistema actualiza la fecha de vencimiento de la licencia, mantiene la misma clave asignada, registra el cobro como una nueva transacción de alquiler y suma los puntos de fidelidad generados. *Cambio v2.0: el cobro se registra como una transacción. Motivo: la v1.0 no decía dónde queda el pago de la prórroga; sin registrarlo no aparecería en el historial del cliente (6.2.4) ni en las métricas de ingresos del administrador.*
- **Flujos alternativos:**
   - **FA-01 (Reactivación con recargo durante el periodo de cortesía):** Al entrar a "Mi Biblioteca", el sistema detecta que la fecha límite ha vencido hace menos de 3 días naturales. La licencia aparece con el acceso bloqueado ("SUSPENDIDO"). Si el cliente pulsa "Reactivar licencia", el sistema calcula los días naturales de retraso, suma el recargo fijo de 1,50 € por día de retraso (RN-02) a la tarifa semanal y solicita confirmación. Una vez abonado, el juego vuelve a estado "ACTIVO". La reactivación cuenta como la única extensión del alquiler. *Cambio v2.0: la reactivación cuenta como la única extensión. Motivo: si no contara, un cliente podría dejar vencer el alquiler a propósito, reactivarlo y extenderlo después, saltándose RN-07.*
   - **FA-02 (Revocación definitiva por impago prolongado y asignación a reservas):** Si transcurren más de 3 días naturales desde el vencimiento sin que el cliente renueve (RN-03), el sistema revoca automáticamente la licencia: desvincula el juego de la biblioteca del usuario, restringe su cuenta para nuevos alquileres y libera la clave. Acto seguido, comprueba si existen clientes en la cola de reservas para ese título (RN-04): si hay lista de espera, aparta la clave de inmediato para el primero de la fila; en caso contrario, la clave vuelve al estado "DISPONIBLE" en la tienda. *Cambio v2.0: la clave se aparta en lugar de asignarse. Motivo: mismo criterio que RN-04: no se cobra al cliente de la cola sin su confirmación.*
   - **FA-03 (Fin de un alquiler que ya usó su extensión):** Al llegar la fecha límite, el sistema cierra la licencia y libera la clave como en FA-02, sin periodo de cortesía y sin restringir la cuenta. *Cambio v2.0: flujo nuevo. Motivo: con RN-07 un alquiler que ya usó su extensión no puede renovarse, así que no tiene sentido darle cortesía ni sancionar al cliente: simplemente termina.*
- **Excepciones:**
   - **E-01 (Intento de prórroga sobre licencia ya revocada):** Si el cliente intenta renovar cuando ya han pasado más de 3 días de retraso y la clave ha sido liberada (CL-02), el sistema informa de que la licencia expiró definitivamente y debe tramitar un nuevo alquiler desde la tienda tras regularizar su cuenta.
- **Postcondiciones:**
   - Si se renueva o reactiva: la fecha límite del alquiler se amplía y el acceso al juego permanece habilitado en "Mi Biblioteca".
   - Si expira el periodo de gracia sin pago: la licencia queda revocada y la clave pasa al primer usuario en reserva o al inventario libre.

## 6.10.1. Entidades del sistema

- **Videojuego:** Representa los títulos disponibles en el catálogo nativo de la plataforma, sus fichas técnicas, precios de compra y tarifas semanales de alquiler.
- **ClaveDigital:** Representa los códigos de activación individuales e internos asociados a un videojuego de la plataforma, controlando su estado ('DISPONIBLE', 'ASIGNADA' o 'EN_ALQUILER').
- **Cliente:** Almacena la información de los usuarios registrados, sus credenciales cifradas, historial de puntos de fidelidad y estado de su cuenta.
- **Transaccion:** Cabecera de la operación comercial realizada (venta definitiva, contrato de alquiler o extensión de un alquiler), fecha, importe total y cliente asociado. *Cambio v2.0: se añade la extensión como tipo de operación. Motivo: el pago de las prórrogas debe constar en el historial y en las métricas (ver CU-04, paso 6).*
- **LineaTransaccion:** Detalle individual de cada videojuego incluido en una transacción (cantidad, precio aplicado y clave entregada). En los alquileres, la cantidad son las semanas contratadas y el precio, la tarifa semanal. *Cambio v2.0: se añade la clave entregada. Motivo: permite que el cliente consulte su código después de comprar (RF-06).*
- **AlquilerDetalle:** Registro dependiente de la transacción de alquiler para controlar la fecha límite de caducidad, el estado de la licencia ('ACTIVO', 'SUSPENDIDO' o 'REVOCADO'), los recargos acumulados por demora y las extensiones ya usadas. *Cambio v2.0: se añaden las extensiones usadas. Motivo: es el dato que permite aplicar el límite de una extensión de RN-07.*
- **Reserva:** Registro en lista de espera (FIFO) para clientes que aguardan la liberación de claves de un título agotado, con la clave que se le aparta al llegar su turno. *Cambio v2.0: se añade la clave apartada. Motivo: hay que guardar qué clave se reservó para el cliente para que nadie más pueda comprarla (RN-04).*
- **UsuarioSistema:** Credenciales y privilegios exclusivos del rol de Administrador para la gestión global de la plataforma.

## 6.10.2 Atributos principales

Los atributos añadidos en la v2.0 van en negrita.

- **Videojuego:** id (PK), titulo (UNIQUE), genero, pegi, sinopsis, precio_venta, precio_alquiler_semana, activo.
- **ClaveDigital:** id (PK), videojuego_id (FK), codigo_activacion (UNIQUE), estado ('DISPONIBLE' / 'ASIGNADA' / 'EN_ALQUILER').
- **Cliente:** id (PK), username (UNIQUE), password_hash, email (UNIQUE), telefono, puntos_fidelidad, sancionado.
- **Transaccion:** id (PK), cliente_id (FK), usuario_sistema_id (FK), fecha_hora, tipo ('VENTA' / 'ALQUILER'), total.
- **LineaTransaccion:** id (PK), transaccion_id (FK), videojuego_id (FK), **clave_digital_id (FK)**, cantidad, precio_unitario.
- **AlquilerDetalle:** id (PK), transaccion_id (FK, UNIQUE), clave_digital_id (FK), fecha_limite, recargo_demora, estado_licencia, **renovaciones**.
- **Reserva:** id (PK), cliente_id (FK), videojuego_id (FK), **clave_digital_id (FK)**, fecha_reserva, estado_reserva ('PENDIENTE' / 'COMPLETADA').
- **UsuarioSistema:** id (PK), username (UNIQUE), password_hash, rol.

*Cambio v2.0: se añaden los atributos marcados en negrita y Videojuego.titulo pasa a ser único. Motivo: LineaTransaccion.clave_digital_id guarda qué clave se entregó en cada compra, porque RF-06 exige que el cliente pueda consultarla en su biblioteca y el modelo v1.0 no la registraba; Reserva.clave_digital_id guarda la clave apartada para el primero de la cola, que RN-04 necesita para que nadie más la compre mientras tanto; AlquilerDetalle.renovaciones cuenta las extensiones usadas, sin lo cual no se puede aplicar el límite de RN-07; y el título único evita fichas duplicadas en el catálogo. Transaccion.usuario_sistema_id se mantiene como en la v1.0, pero no se rellena, porque todas las operaciones comerciales las realiza un cliente.*

*Cambio v2.0: el esquema físico añade restricciones CHECK (estados, PEGI 3/7/12/16/18, precios mayores que 0, puntos no negativos) e índices para las consultas de stock, caducidades y cola de reservas. Motivo: la v1.0 solo describía el modelo lógico; las restricciones impiden que un error de programación guarde datos inválidos aunque salte la validación de los servicios, y los índices mantienen rápidas las consultas que se repiten en cada pantalla y en la revisión periódica de vencimientos (RNF-02).*

## 6.10.3 y 6.10.4. Relaciones y cardinalidades

- Un Videojuego contiene muchos (1..*) códigos en el inventario de ClaveDigital; cada ClaveDigital pertenece exactamente a un (1..1) Videojuego.
- Un Cliente puede realizar muchas (0..*) Transacciones; cada Transaccion pertenece exactamente a un (1..1) Cliente.
- Una Transaccion contiene una o muchas (1..*) LineaTransacciones; cada línea referencia exactamente a un (1..1) Videojuego.
- Una Transaccion de tipo alquiler tiene asociado como máximo un (0..1) registro de AlquilerDetalle, el cual vincula la licencia temporal con su ClaveDigital específica: el contrato inicial tiene uno y las transacciones de extensión no tienen ninguno, porque prolongan el del contrato original. *Cambio v2.0: en la v1.0 era exactamente uno (1..1). Motivo: las extensiones se registran como transacciones de alquiler (CU-04) pero no crean un alquiler nuevo; con 1..1 cada extensión tendría que duplicar el registro del alquiler.*
- Un Cliente puede registrar muchas (0..*) Reservas; cada Reserva involucra a un (1..1) Videojuego de la lista de espera.
- Un UsuarioSistema (Administrador) puede supervisar o registrar operaciones y altas en el sistema.

## 6.10.5. Diagrama Entidad-Relación Conceptual

| Entidad Origen | Cardinalidad | Entidad Destino | Tipo de Relación / Descripción |
| --- | --- | --- | --- |
| Videojuego | 1 : N | ClaveDigital | Un videojuego posee múltiples códigos de activación individuales en el inventario. |
| Cliente | 1 : N | Transaccion | Un cliente puede realizar múltiples operaciones comerciales a lo largo del tiempo. |
| Transaccion | 1 : N | LineaTransaccion | Una transacción comercial contiene una o varias líneas de detalle con los juegos adquiridos. |
| Transaccion (Alquiler) | 1 : 0..1 | AlquilerDetalle | La transacción que contrata un alquiler genera un registro satélite exclusivo con fechas y estado de licencia; las extensiones no generan otro. *Cambio v2.0: antes 1 : 1. Motivo: las extensiones son transacciones sin alquiler propio (ver 6.10.3).* |
| Cliente | 1 : N | Reserva | Un cliente puede apuntarse a varias listas de espera simultáneas para juegos agotados. |
| Videojuego | 1 : N | Reserva | Un videojuego agotado agrupa múltiples solicitudes en su cola de espera FIFO. |

(Nota: El diagrama visual gráfico y el esquema relacional DDL físico para MySQL 8.x están en la carpeta /docs/modelo-datos/ del repositorio; el DDL está en src/main/resources/sql/schema.sql) *Cambio v2.0: ya están incorporados. Motivo: la v1.0 indicaba que se incorporarían durante el desarrollo.*

## 6.11. Arquitectura de la aplicación

![Arquitectura en capas v2.0](diagramas/arquitectura-capas-v2.png)

*Cambio v2.0: el diagrama mantiene las cuatro capas de la v1.0 y las redibuja con los paquetes reales: se añade RN-07 a los servicios, el pool y las transacciones aparecen en el paquete persistence y se incluye el respaldo H2. Motivo: el diagrama de la v1.0 era una propuesta previa a la programación; el actual refleja la estructura que tiene el código, de modo que cada caja corresponde a un paquete del proyecto.*

- **Capa de Presentación (Presentación / UI):** Construida con JavaFX y archivos FXML, se encarga de la interacción visual con el usuario. Los controladores recogen las acciones realizadas en la interfaz (como pulsar en "Comprar", "Alquilar" o "Mi Biblioteca"), muestran notificaciones no intrusivas y delegan el procesamiento real a los servicios inferiores. *Cambio v2.0: se usan los nombres reales de los botones. Motivo: los de la v1.0 eran ejemplos provisionales; en la interfaz final los botones son más cortos para que quepan en las tarjetas del catálogo.*
- **Capa de Lógica de Negocio (Servicios / Services):** Es el núcleo funcional de la aplicación. Contiene la implementación estricta de las reglas de negocio del sistema (por ejemplo, el control de límite de 2 alquileres simultáneos de la regla RN-01, el cómputo de semanas y el recargo de 1,50 € por día de retraso de la RN-02, o la priorización FIFO en la cola de reservas de la RN-04). Asimismo, integra el cliente HTTP asíncrono para gestionar las consultas a la API de IA con un límite de tiempo (timeout) de 4 segundos.
- **Capa de Acceso a Datos (DAO / Repositorios):** Actúa como pasarela intermedia entre la lógica de negocio y la base de datos. Encapsula las sentencias SQL puras ejecutadas mediante JDBC, que se ejecutan sobre la conexión que le pasa el servicio. *Cambio v2.0: el pool de conexiones y el control transaccional pasan a la capa de persistencia. Motivo: una compra usa varios DAO (claves, transacciones y puntos); si cada DAO controlara su propia transacción no podrían deshacerse juntos, como exige RNF-03.*
- **Capa de Persistencia (Base de Datos):** Compuesta por el motor relacional MySQL 8.x, almacena de forma permanente la información estructurada de usuarios, catálogo, lotes de claves digitales, transacciones y listas de espera. Si el servidor MySQL no está disponible, la aplicación usa automáticamente una base de datos H2 embebida en modo MySQL. El pool de conexiones (HikariCP) y la integridad transaccional mediante el control explícito de setAutoCommit(false), commit() y rollback() se agrupan en un paquete propio, persistence. *Cambio v2.0: el pool y las transacciones se agrupan en el paquete persistence y se añade el respaldo H2. Motivo: en la v1.0 se atribuían a la capa DAO; separarlos deja a los DAO solo con el SQL y permite que el servicio decida qué operaciones forman una transacción (RNF-03). El respaldo H2 permite ejecutar y evaluar la aplicación en cualquier equipo sin instalar MySQL.*
- **Justificación técnica:** Esta separación estricta en capas aísla la interfaz gráfica y el motor de almacenamiento. Como resultado, las reglas de negocio y los servicios son completamente independientes de la interfaz de usuario, lo que facilita enormemente el mantenimiento del código fuente y la realización de pruebas unitarias automatizadas.

## 6.12. Diseño inicial de clases

![Diagrama de clases v2.0](diagramas/clases-v2.png)

1. **Videojuego:** Encapsula los atributos técnicos y descriptivos de cada título nativo de la plataforma. Se vincula con el inventario a través de la agregación de instancias de ClaveDigital e indica si hay stock con hayStock().
2. **ClaveDigital:** Modifica su estado de manera dinámica (DISPONIBLE, ASIGNADA, EN_ALQUILER) según las transacciones procesadas. El cambio se aplica directamente en la base de datos y solo si la clave sigue en el estado esperado, para que dos clientes nunca reciban la misma clave.
3. **Cliente:** Modela al usuario autenticado, gestiona su saldo acumulado de puntos de fidelización y valida si cumple las condiciones para tramitar nuevos alquileres (puedeAlquilar()) y para canjear puntos (puedeCanjearPuntos()).
4. **Transaccion y LineaTransaccion:** Representan de forma atómica la operación comercial (cabecera y desglose). El cálculo de importes, descuentos, recargos y puntos se hace en un servicio (CalculadoraImportes), compartido por compra, alquiler y extensiones.
5. **AlquilerDetalle:** Custodia el ciclo de vida del alquiler temporal y ejecuta el cómputo de recargos por demora (calcularPenalizacion()) aplicando 1,50 € por cada día transcurrido tras el vencimiento; también indica si supera el periodo de cortesía, si puede extenderse y el color del semáforo.
6. **Reserva:** Gestiona la posición en cola de espera (FIFO) para títulos que han agotado sus claves disponibles; la asignación de la clave liberada la realiza el servicio AsignadorReservas.

*Cambio v2.0: las operaciones que en la v1.0 estaban en las entidades y necesitan la base de datos o varias entidades a la vez se trasladan a la capa de servicios y DAO, y algunos tipos de datos cambian (tabla siguiente). Motivo: una entidad no puede acceder a la base de datos sin saltarse la arquitectura en capas de 6.11 (RNF-04), y el dinero y las fechas necesitaban tipos exactos para que los importes y los vencimientos de RN-02 cuadren. El diagrama anterior ya refleja la implementación.*

| En el diagrama v1.0 | En la implementación v2.0 |
| --- | --- |
| Videojuego.obtenerCatalogo(), verificarDisponibilidad() | Catálogo en TiendaService/VideojuegoDAO; disponibilidad con hayStock() |
| ClaveDigital.cambiarEstado(nuevoEstado) | ClaveDigitalDAO.cambiarEstado(), solo si sigue en el estado esperado |
| Cliente.agregarPuntos(pts) | ClienteDAO.actualizarPuntos(), en la misma transacción que el cobro |
| Transaccion.procesarCobro() | TiendaService (compra y alquiler) y BibliotecaService (extensiones) |
| LineaTransaccion.calcularSubtotal() | CalculadoraImportes, única para todas las operaciones |
| Reserva.activarReserva() | AsignadorReservas.asignarClaveLibre() |
| AlquilerDetalle.fechaLimite: LocalDate | LocalDateTime, porque la regla habla de fecha y hora exacta |
| total, precioUnitario, recargoDemora: double | BigDecimal, para evitar errores de redondeo con dinero |
| estado, estadoLicencia, estadoReserva: String | Enumerados (EstadoClave, EstadoLicencia, EstadoReserva) |

## 6.13. Diseño de la interfaz de usuario

La interfaz se estructura bajo el paradigma de una plataforma de distribución digital y biblioteca de juegos de escritorio, ofreciendo una experiencia fluida e intuitiva tanto para el jugador como para el administrador a través de tres áreas principales:

*Cambio v2.0: cada área se acompaña de una captura de la aplicación real en lugar de las imágenes de diseño iniciales. Motivo: las imágenes de la v1.0 se hicieron en una etapa muy temprana, antes de programar, y ya no coinciden con las pantallas; las capturas muestran cómo se ha llevado a la práctica el diseño descrito en este apartado y permiten comprobar cada cambio que se indica a continuación.*

1. **Pantalla de Tienda y Catálogo Digital:**
   - Vista en cuadrícula con tarjetas visuales de los títulos disponibles, indicando carátula, género, clasificación PEGI y opciones duales de adquisición: botón de "Compra definitiva" y botón de "Alquiler temporal por semanas". Como el catálogo no almacena imágenes, la carátula es un bloque de color con las iniciales del título. *Cambio v2.0: la carátula es un bloque de color con las iniciales. Motivo: el modelo de datos de la v1.0 (6.10) no incluye imágenes de carátula y añadirlas no responde a ningún requisito.*
   - Barra superior con buscador en lenguaje natural conectado al motor semántico de IA y filtros tradicionales (género, rango de precio).
   - Panel de confirmación modal: desglosa semanas a contratar, cálculo automático de fecha límite, canje opcional de puntos de fidelidad y aviso de pase a cola de reserva si el título se encuentra agotado.

![Figura 1. Pantalla de Tienda: catálogo en tarjetas con carátula de iniciales, buscador con IA y filtros. Celeste está agotado y el cliente ya figura en su lista de espera.](capturas/tienda.png)

2. **Pantalla de "Mi Biblioteca" y Gestión de Licencias:**
   - Panel personal del cliente que lista exclusivamente los títulos adquiridos, con la clave de activación de cada uno. *Cambio v2.0: se muestra la clave de cada título. Motivo: es lo que el cliente ha comprado y la necesita para activar el juego (RF-06).*
   - Segmentación visual clara entre licencias permanentes y temporales. Los alquileres activos muestran un contador decreciente de días restantes con código de semáforo visual (verde: más de 2 días restantes; naranja: 2 días o menos, incluido "vence hoy"; rojo: suspendido por demora en periodo de cortesía). *Cambio v2.0: el naranja pasa a "2 días o menos". Motivo: la v1.0 definía el verde como "más de 2 días" y el naranja como "último día", así que el tramo de 1 a 2 días se quedaba sin color.*
   - Acciones contextuales por título: botón "Extender alquiler" (disponible una sola vez, en los 3 últimos días) o "Reactivar licencia" (calculando y cobrando el recargo acumulado de 1,50 €/día). *Cambio v2.0: "Extender alquiler" solo está disponible una vez y en los 3 últimos días. Motivo: aplica RN-07.*
   - Pestañas con el historial de compras (saldo de puntos incluido) y con las reservas del cliente. *Cambio v2.0: pestañas nuevas. Motivo: el apartado 6.2.4 de la v1.0 ya dice que el cliente accede a "su historial de compras y puntos de fidelidad", pero el diseño de la interfaz no le daba pantalla.*

![Figura 2. Mi Biblioteca: licencias permanentes y temporales, clave de activación, semáforo y acciones de extender o reactivar.](capturas/biblioteca.png)

3. **Panel de Administración y Catalogación Asistida:**
   - Entorno con acceso restringido para la gestión del inventario global y catálogo nativo.
   - Formulario de alta y edición con el botón "Autocompletar ficha con IA", el cual rellena automáticamente la sinopsis, género y PEGI a partir del título introducido mediante peticiones asíncronas a la API de Gemini.
   - Módulo de inyección de lotes de claves digitales alfanuméricas, supervisor del estado del stock de licencias y visor del orden de clientes en las colas de reservas FIFO. Las claves apartadas para una reserva se muestran como "Apartada para una reserva" y no cuentan como libres. *Cambio v2.0: las claves apartadas se distinguen de las libres. Motivo: siguen en estado DISPONIBLE, pero ya no se pueden vender (RN-04); contarlas como libres daba al administrador un stock falso.*

![Figura 3. Panel de Administración, pestaña Claves digitales: carga de lotes y estado de cada clave; la clave apartada para una reserva se distingue de las libres.](capturas/admin-claves.png)

   - Resumen con las métricas de ingresos y la auditoría de transacciones, y pestaña de cuentas registradas desde la que se levanta la restricción por impago. *Cambio v2.0: pantallas nuevas. Motivo: 6.2.4 ya prevé "supervisar métricas de ingresos y administrar las cuentas registradas", y RN-03 necesita un lugar desde el que levantar la restricción.*

![Figura 4. Panel de Administración, pestaña Resumen: métricas de ingresos, stock de claves (incluidas las apartadas) y auditoría de transacciones.](capturas/admin-resumen.png)

En la pantalla de inicio de sesión hay, de forma provisional durante el desarrollo, dos accesos rápidos a las cuentas de prueba (un cliente y el administrador). *Cambio v2.0: se añaden dos accesos rápidos a cuentas de prueba. Motivo: agilizan las pruebas durante el desarrollo; no forman parte del diseño final y se quitarán en la versión definitiva.*

![Figura 5. Pantalla de inicio de sesión con registro de cuenta y los dos accesos rápidos de prueba.](capturas/login.png)

## 6.14. Tecnologías propuestas

| Elemento | Tecnología prevista | Justificación |
| --- | --- | --- |
| Lenguaje principal | Java 21 LTS | Cumple el requisito obligatorio del enunciado formativo. Proporciona tipado estricto, alta estabilidad, rendimiento óptimo para arquitecturas desacopladas y acceso a APIs modernas de red (java.net.http.HttpClient). *Cambio v2.0: se fija Java 21. Motivo: la v1.0 permitía 17 o 21; se elige la 21 porque es la LTS más reciente y coincide con la versión de JavaFX 21.* |
| Control de versiones | Git + GitHub | Requisito normativo para la gestión del ciclo de vida del software, control evolutivo mediante ramas, registro cronológico de commits y organización del repositorio de documentación. |
| Entorno de desarrollo | Visual Studio Code / Antigravity IDE | Entorno exigido por el enunciado del Proyecto Integral II, con soporte para proyectos Maven y depuración de JavaFX. *Cambio v2.0: sustituye a IntelliJ IDEA. Motivo: el enunciado del Proyecto Integral II pide configurar el entorno en Visual Studio Code y usar un asistente de IA integrado, como Antigravity.* |
| Base de datos | MySQL 8.0 (respaldo H2 en modo MySQL) | Motor estándar de base de datos relacional que garantiza el cumplimiento de transacciones ACID, integridad referencial mediante claves foráneas y restricciones de unicidad (UNIQUE) para el inventario de códigos. Si MySQL no está arrancado, la aplicación usa H2 embebido; las pruebas automáticas usan H2 en memoria. *Cambio v2.0: se añade el respaldo H2. Motivo: permite ejecutar y evaluar la aplicación en cualquier equipo sin instalar MySQL, y que las pruebas automáticas no toquen datos reales.* |
| Persistencia y acceso a datos | JDBC directo + HikariCP | Permite trabajar directamente con consultas SQL sin sobrecarga de capas abstractas complejas, ofreciendo control transaccional explícito (commit / rollback) y un pool de conexiones de alto rendimiento. |
| Interfaz gráfica de usuario | JavaFX 21 + FXML + CSS | Permite desacoplar de forma limpia la presentación visual (vistas FXML y hojas de estilo CSS) de la lógica de los controladores Java y los servicios de negocio. *Cambio v2.0: se prescinde de Scene Builder. Motivo: las vistas FXML las generó el asistente de IA como texto y se ajustaron en el editor (ver 6.18, nº 4), así que Scene Builder no hacía falta.* |
| Integración de IA | API REST de Google Gemini (modelo gemini-3.5-flash-lite) | Integración externa mediante peticiones HTTP asíncronas en formato JSON estructurado, logrando baja latencia para el autocompletado y búsqueda semántica sin sobrecargar la aplicación con modelos locales pesados. *Cambio v2.0: se concreta el modelo gemini-3.5-flash-lite, configurable en el fichero .env. Motivo: la v1.0 no fijaba modelo. Se empezó con gemini-2.5-flash, pero Google lo retiró el 01/12/2026; Flash-Lite es la variante más rápida y ayuda a respetar el límite de 4 segundos de RNF-05.* |
| Seguridad de credenciales | BCrypt (jBCrypt) | Algoritmo estándar de hashing criptográfico unidireccional con salting automático para garantizar el almacenamiento seguro de contraseñas de clientes y administradores, cumpliendo con el RNF-01. |
| Librerías auxiliares | Gson, dotenv-java, SLF4J, JUnit 5 | Lectura y escritura de JSON para la API de IA, credenciales fuera del código (.env), registro de eventos y pruebas automáticas. *Cambio v2.0: librerías nuevas. Motivo: son necesarias para la implementación y la v1.0 no las citaba.* |

## 6.15. Registro del uso de inteligencia artificial

| ID | Tarea | Herramienta | Objetivo | Resultado | Decisión tomada |
| --- | --- | --- | --- | --- | --- |
| IA-01 | Definición de reglas de negocio | ChatGPT / Gemini | Plantear restricciones reales para el flujo de licencias temporales y alquileres | Sugirió recargos tasados por horas exactas y firma digital de contratos por cada préstamo. | Se simplificó a un cómputo por semanas completas (7 días naturales) con recargo fijo por día de mora (1,50 €/día) para garantizar la viabilidad del desarrollo. |
| IA-02 | Análisis de casos límite | Gemini | Identificar situaciones de concurrencia y conflicto en la rotación de licencias. | Detectó el conflicto de liberar claves al público general cuando existen usuarios aguardando en cola. | Se incorporó la regla de negocio RN-04 para priorizar automáticamente la reasignación de claves a la lista de reservas FIFO antes de devolverlas a la tienda. |
| IA-03 | Revisión del modelo de datos | Claude / Gemini | Evaluar cardinalidades y normalización de compras frente a alquileres. | Propuso una única tabla de transacciones agrupando ventas y alquileres mediante múltiples campos nulos opcionales. | Se rechazó la estructura de tabla única; se diseñó la entidad satélite normalizada AlquilerDetalle (relación 1:1) para aislar fechas límite, claves asignadas, estados de licencia y penalizaciones. |
| IA-04 | Integración de IA en el software | Gemini | Diseñar una funcionalidad asistida por IA útil y viable sin implementar un chatbot complejo. | Planteó asistentes conversacionales abiertos con memoria de diálogo continua o motores pesados locales. | Se seleccionó una integración ligera vía API REST con la API de Google Gemini: autocompletado de fichas técnicas para el administrador y buscador semántico de catálogo para el cliente. |

El uso de IA durante la implementación (generación de código, refactorización y optimización) se registra en el apartado 6.18. *Cambio v2.0: referencia al apartado nuevo 6.18. Motivo: el enunciado del Proyecto Integral II exige registrar el uso de la IA durante la implementación.*

## 6.16. Evaluación crítica del uso de IA

- **¿En qué tareas te ha resultado útil la IA? (6.16.1):** Ha resultado especialmente productiva para contrastar escenarios operativos y detectar casos límite no contemplados inicialmente, tales como la concurrencia entre revocaciones automáticas de licencias por mora y colas de espera FIFO. Asimismo, ha servido de catalizador para agilizar la redacción estructurada de especificaciones formales de casos de uso y la organización modular de los requisitos funcionales y no funcionales.
- **¿Qué propuestas de la IA has rechazado? (6.16.2):** Se descartaron sugerencias que añadían una complejidad técnica desproporcionada para un proyecto individual de ámbito formativo, como implementar un asistente conversacional tipo chatbot flotante con persistencia de contexto, la integración con pasarelas de pago telemático reales (Stripe o PayPal) o la sincronización multi-tienda con plataformas externas como Steam o Epic Games.
- **¿Has detectado algún error o propuesta inadecuada? (6.16.3):** En la fase de diseño relacional, la IA intentó unificar las ventas definitivas y los contratos de alquiler temporal en una única tabla con numerosos campos opcionales nulos. Esto vulneraba las formas normales de bases de datos e introducía inconsistencias operativas graves, como permitir valores nulos en el control de fechas de caducidad o asociar estados de expiración a títulos adquiridos de forma permanente.
- **¿Qué decisiones has tomado tú directamente? (6.16.4):** Se determinó el alcance exacto de la plataforma (sistema nativo de licencias y claves digitales), la elección del stack técnico basado en JavaFX y persistencia directa JDBC con HikariCP frente a frameworks de mayor sobrecarga, la fijación precisa de tarifas y penalizaciones (recargo de 1,50 €/día tras 3 días de gracia) y el diseño de la interfaz orientado a un catálogo digital de escritorio con el panel personal de "Mi Biblioteca".
- **¿Ha cambiado el diseño inicial de tu proyecto como consecuencia de utilizar IA? (6.16.5):** Sí, pero no en su concepto de partida, sino en la profundidad y blindaje de su lógica interna. La idea original siempre fue una plataforma propia e independiente de distribución de licencias digitales. Sin embargo, en las primeras iteraciones la IA malinterpretó el enfoque sugiriendo integraciones con tiendas externas (como Steam) y dinámicas propias de mostrador físico. Tras corregir y reconducir a la herramienta hacia un ecosistema cerrado y nativo, la IA resultó clave para evolucionar el sistema: ayudó a diseñar la gestión avanzada de estados para el inventario interno (ClaveDigital), estructuró el ciclo de vida del alquiler temporal en "Mi Biblioteca" con suspensiones por mora, e introdujo el sistema de reservas automáticas FIFO ante roturas de stock. Como resultado, el proyecto mantuvo intacta su esencia original, pero ganó una arquitectura técnica y unas reglas de negocio mucho más sólidas y consistentes.

## 6.17. Registro de cambios v1.0 → v2.0

La implementación mantiene el concepto, los requisitos y la arquitectura de la v1.0; los cambios concretan reglas que la v1.0 dejaba abiertas o corrigen problemas encontrados al programar y probar la aplicación.

| Apartado | Cambio | Motivo |
| --- | --- | --- |
| 6.1 | Nombre del proyecto: LudoKey | La v1.0 lo dejaba pendiente. |
| 6.2.4, 6.6 (RN-03) | El administrador levanta la restricción por impago | La v1.0 no fijaba cómo se regulariza una cuenta. |
| 6.3.1 | Contraseña fuerte en el autorregistro | Reforzar RNF-01. |
| 6.3.2 | Cobros simulados con confirmación directa | Se elige una de las dos opciones de la v1.0. |
| 6.4 (RF-06), 6.10 | La compra guarda la clave entregada (LineaTransaccion.clave_digital_id) | El modelo v1.0 no permitía al cliente volver a consultar su clave. |
| 6.6 (RN-01, RN-02, RN-05) | Se concretan el cupo de alquileres, el cómputo de días de retraso y los puntos | Ambigüedades detectadas al programar las reglas. |
| 6.6 (RN-04), 6.8 (CU-04), 6.10 | La clave liberada se aparta para el primero de la cola (Reserva.clave_digital_id) | La v1.0 no indicaba si la asignación se cobraba. |
| 6.6 (RN-07), 6.8 (CU-03, CU-04), 6.10 | Regla nueva: alquiler de 1 o 2 semanas y una sola extensión en los 3 últimos días (AlquilerDetalle.renovaciones) | Las prórrogas encadenadas permitían alquileres sin límite. |
| 6.8 (CU-04), 6.10.3, 6.10.5 | Cada extensión se registra como transacción; la relación Transaccion–AlquilerDetalle pasa a 0..1 | Que el cobro conste en el historial y en las métricas de ingresos. |
| 6.9 (CL-02, CL-03) | Comprobación del estado en la base de datos y carga de lotes "todo o nada" | Evitar dobles cobros y lotes cargados a medias. |
| 6.10 | Restricciones CHECK, índices y título único | Integridad en la propia base de datos y rendimiento (RNF-02). |
| 6.11 | Pool y transacciones en un paquete propio (persistence); respaldo H2; diagrama redibujado con los paquetes reales | Separar el SQL del control transaccional (RNF-03), poder ejecutar la aplicación sin MySQL y que el diagrama coincida con el código. |
| 6.12 | Operaciones del diagrama de clases trasladadas a servicios; BigDecimal, LocalDateTime y enumerados; diagrama actualizado | Arquitectura en capas (RNF-04) y exactitud en importes y fechas. |
| 6.13 | Carátula generada, semáforo naranja de 2 días o menos, historial, reservas, métricas, cuentas y claves apartadas diferenciadas; capturas reales en lugar de las imágenes iniciales | Ajustes al modelo de datos, tramo del semáforo sin color, funciones ya previstas en 6.2.4 y pantallas de la v1.0 anteriores a la programación. |
| 6.14 | Java 21; VS Code / Antigravity en lugar de IntelliJ; H2; FXML sin Scene Builder; modelo gemini-3.5-flash-lite; librerías auxiliares | Requisito del enunciado del Proyecto Integral II, retirada de gemini-2.5-flash y necesidades de la implementación. |
| 6.18 – 6.20 | Apartados nuevos: registro de IA en la implementación, refactorizaciones y optimizaciones | Requisitos de la entrega del Proyecto Integral II. |

## 6.18. Registro de uso de IA en la implementación

Intervenciones de los asistentes de IA que han influido de forma significativa en el código. Las sugerencias menores no se registran.

| Nº | Tarea | Herramienta IA | Objetivo | Resultado y decisión |
| --- | --- | --- | --- | --- |
| 1 | Estructura inicial | Antigravity (Gemini) | Crear el proyecto Maven Java 21 con JavaFX, HikariCP y la configuración del IDE. | Aceptado, ajustando versiones y el perfil de arranque. Se quitó después una dependencia de SQLite que no se usaba. |
| 2 | Persistencia | Antigravity (Gemini) | Esquema SQL, entidades y DAOs JDBC con transacciones. | Aceptado el modelo de 8 tablas con la entidad satélite AlquilerDetalle. Se añadió el respaldo automático a H2. |
| 3 | Servicios y reglas de negocio | Antigravity (Gemini) | Servicios de negocio e integración con Gemini con timeout de 4 s. | Aceptada la estructura. La IA añadió un plan B que inventaba sinopsis y géneros si fallaba la API; se eliminó (nº 11). |
| 4 | Interfaz JavaFX | Antigravity (Gemini) | Vistas FXML, controladores, CSS y navegación. | Aceptado con cambios de diseño. |
| 5 | Detección de errores | Claude Code (Claude Opus 5.5) | Revisar todo el proyecto contra este documento. | Detectó que RN-04 no asignaba ninguna clave, que los DAO ocultaban errores y la transacción hacía commit igualmente, que las prórrogas no cobraban, que no se guardaba la clave comprada y que un cliente podía prorrogar el alquiler de otro. Todo se verificó y se corrigió. |
| 6 | Decisión de diseño (RN-04) | Claude Code | Concretar qué significa asignar la clave al primero de la cola. | La IA planteó tres opciones. El autor eligió apartar la clave sin cobrar: el cliente decide si la compra o la alquila. |
| 7 | Decisión de diseño (CU-04, RN-03) | Claude Code | Registrar el cobro de las prórrogas y definir cómo se levanta la sanción. | El autor eligió registrar cada pago como transacción y que la sanción la levante el administrador. Se descartó que caducara sola, porque el documento no fija plazo. |
| 8 | Refactorización R-1 | Claude Code | Quitar el código de conexión duplicado en los DAO. | Aceptados JdbcDAO, TransactionManager y DataAccessException. Se descartó la variante con ThreadLocal. |
| 9 | Refactorización R-2 | Claude Code | Quitar la lógica de cobro triplicada. | Aceptados CalculadoraImportes e ImporteDTO, reutilizados en las prórrogas. |
| 10 | Refactorización R-3 | Claude Code | Separar responsabilidades. | Aceptados VencimientoService, AsignadorReservas, AppConfig y Vista con control de rol. |
| 11 | Comportamiento de la IA (CL-04) | Claude Code | Ajustar la integración con Gemini a este documento. | Se eliminó el plan B que inventaba datos. La clave de la API viaja en una cabecera, se pide la respuesta en JSON y se descartan los ids que no existen en el catálogo. |
| 12 | Optimización O-1 | Claude Code | Quitar las consultas N+1 del catálogo. | La IA propuso GROUP BY o subconsulta; se eligió la subconsulta. |
| 13 | Optimización O-2 | Claude Code | Quitar las consultas N+1 de la biblioteca y el historial. | Aceptada la consulta única con JOIN (BibliotecaDAO). |
| 14 | Optimización O-3 | Claude Code | Proceso de caducidades eficiente y desatendido. | Aceptados el UPDATE masivo, el índice y la ejecución en segundo plano. |
| 15 | Seguridad | Claude Code | Reforzar la base de datos y las cuentas. | Aceptadas las restricciones CHECK, las actualizaciones condicionales contra la doble venta, la contraseña fuerte y la comprobación de rol en los servicios. El autor decidió mantener las cuentas y botones de prueba como modo depuración. |
| 16 | Pruebas | Claude Code | Que las pruebas no toquen la base de datos real. | H2 en memoria para los tests y 30 pruebas automáticas. Al probar la aplicación real se encontró y corrigió un fallo que los tests no cubrían (el panel de administración no abría sin ventas). |
| 17 | Interfaz | Claude Code | Corregir el orden de las tablas y la navegación. | Las columnas ordenaban texto en lugar del valor real; se creó ui/Tablas. La barra superior pasa a resaltar la sección actual. |
| 18 | Regla nueva RN-07 | Claude Code | Impedir alquileres sin límite (se llegó a 426 días encadenando prórrogas). | Regla definida por el autor. La IA señaló que la reactivación permitía saltarse el límite y propuso que contara como la extensión. |
| 19 | Limpieza | Claude Code | Eliminar código repetido o sin uso. | Se eliminaron métodos, campos y ficheros sin uso y se unificaron los diálogos de pago. La IA quitó por error imports válidos; se repusieron y se verificó con el compilador y los tests. |
| 20 | Revisión final | Claude Code | Probar toda la aplicación y revisar la base de datos antes de la entrega. | Pruebas de concurrencia (una sola compra de la última clave), de las reglas y de todas las pantallas. Se corrigió: el modelo gemini-2.5-flash, retirado el 01/12/2026, pasa a gemini-3.5-flash-lite; el panel contaba como libres las claves apartadas; las iniciales de "Baldur's Gate 3" salían "BSG"; se eliminó un color de semáforo sin uso; y se actualizaron el README y el script de arranque. |

**Valoración.** La IA ha sido útil para detectar incoherencias entre el código y este documento y para proponer refactorizaciones con alternativas. Se rechazaron o corrigieron el plan B que inventaba datos, la variante con ThreadLocal y la consulta con GROUP BY. Las decisiones de negocio (cola de reservas, cobro de prórrogas, sanción, RN-07 y modo depuración) las tomó el autor. Todo el código incorporado se ha revisado y probado.

## 6.19. Refactorizaciones

### R-1. Código de conexión duplicado en los DAO y errores silenciados

- **Fragmento inicial:** cada método de cada DAO (unas 15 veces) abría su propia conexión y ocultaba el error:

```java
} catch (SQLException e) {
    System.err.println("[ClaveDigitalDAOImpl] Error en updateEstado: "
            + e.getMessage());
} finally {
    if (closeConn && conn != null) {
        try { conn.close(); } catch (SQLException ignored) {}
    }
}
return false;
```

- **Problema:** además de la duplicación, si un UPDATE fallaba dentro de una compra el DAO devolvía false, el servicio no lo comprobaba y la transacción hacía commit igualmente, incumpliendo RNF-03 y CL-05.
- **Propuesta de la IA:** una clase base JdbcDAO con consultarLista, consultarUno, actualizar e insertar; que los DAO propaguen la excepción; un TransactionManager con lectura() y enTransaccion() que centralice setAutoCommit(false), commit, rollback y close. Como alternativa, guardar la conexión en un ThreadLocal.
- **Cambio aplicado:** se aplicó todo salvo el ThreadLocal, que se descartó por ser menos explícito: cada DAO recibe la Connection como parámetro y así se ve quién controla la transacción.

```java
return actualizar(conn,
        "UPDATE claves_digitales SET estado = ? WHERE id = ? AND estado = ?",
        nuevo, claveId, esperado) == 1;
```

- **Justificación:** los DAO pasan de unas 1.180 a unas 800 líneas, aun teniendo más métodos. Un error de base de datos siempre provoca rollback, y el test siFallaUnPasoSeDeshaceTodaLaCompra lo demuestra.

### R-2. Lógica de cobro duplicada en compra, alquiler y controlador

- **Fragmento inicial:** repetido en comprarVideojuego(), alquilarVideojuego() y en TiendaController:

```java
if (canjearPuntos
        && cliente.getPuntosFidelidad() >= PUNTOS_REQUERIDOS_CANJE) {
    total = subtotal.subtract(DESCUENTO_PUNTOS);
    if (total.compareTo(BigDecimal.ZERO) < 0) total = BigDecimal.ZERO;
    puntosUsados = PUNTOS_REQUERIDOS_CANJE;
}
```

- **Problema:** tres copias de RN-05; la pantalla podía mostrar un total distinto del cobrado, y las prórrogas no cobraban ni sumaban puntos porque no reutilizaban ese código.
- **Propuesta de la IA:** una clase CalculadoraImportes sin estado ni base de datos que devuelva un ImporteDTO (subtotal, recargo, descuento, total y puntos), y dividir los métodos largos en pasos con nombre.
- **Cambio aplicado:** se aceptó. El diálogo de pago y BibliotecaService (prórrogas y reactivaciones) usan la misma calculadora.

```java
ImporteDTO importe = CalculadoraImportes.calcular(
        juego.getPrecioVenta(), BigDecimal.ZERO,
        canjearPuntos, cliente.getPuntosFidelidad());
```

- **Justificación:** RN-05 está en un solo sitio, lo que ve el cliente coincide con lo que se cobra y la regla se prueba sin base de datos (7 tests). comprar() pasa de 80 a 25 líneas.

### R-3. Responsabilidades mezcladas: caducidades, cola FIFO, configuración y navegación

- **Fragmento inicial:** la cola FIFO estaba escrita dos veces y ninguna asignaba la clave:

```java
for (Reserva r : reservas) { // todas y sin clave
    reservaDAO.actualizarEstado(r.getId(), EstadoReserva.COMPLETADA, conn);
}
```

- **Problema:** RN-04 no se cumplía, la misma regla estaba en dos sitios, el .env se cargaba en dos clases y ninguna pantalla comprobaba el rol (RF-10).
- **Propuesta de la IA:** crear VencimientoService (solo caducidades), AsignadorReservas (RN-04 en un único método), AppConfig (configuración) y el enumerado Vista (FXML, título, tamaño y rol de cada pantalla).
- **Cambio aplicado:** se aceptó. Para RN-04, el autor eligió que la clave quede apartada para el primer cliente de la cola, descartando cobrarle sin confirmación.

```java
Optional<Reserva> primera = reservaDAO.findPrimeraEnEspera(conn, videojuegoId);
if (primera.isPresent()
        && reservaDAO.apartarClave(conn, primera.get().getId(), claveId)) { ... }
```

- **Justificación:** cada clase tiene una responsabilidad, la regla FIFO está en un sitio y probada, el control de roles es efectivo y el nombre del programa es una sola constante.

## 6.20. Optimizaciones

### O-1. Consulta N+1 al cargar el catálogo

- **Problema:** findAll() hacía una consulta para los juegos y otra COUNT(*) por cada juego, cada una con su conexión: 8 consultas con 7 juegos y 501 con 500, poniendo en riesgo RNF-02.
- **Propuesta de la IA:** calcular el stock en la misma consulta, con LEFT JOIN y GROUP BY o con una subconsulta correlacionada.
- **Solución final y por qué es mejor:** subconsulta correlacionada en un único SELECT, apoyada en el índice idx_claves_juego_estado, que además excluye las claves apartadas para reservas. Siempre es 1 consulta y 1 conexión. Se descartó el GROUP BY porque obligaba a agrupar por todas las columnas, incluida la sinopsis, sin ventaja real.

### O-2. Consultas N+1 en "Mi Biblioteca" y en el historial

- **Problema:** abrir la biblioteca hacía 1 consulta de transacciones, 1 por cada transacción, 1 por cada línea y 1 por cada alquiler: más de 40 consultas para un cliente con 10 operaciones.
- **Propuesta de la IA:** un DAO de lectura (BibliotecaDAO) con una sola consulta JOIN que devuelva directamente lo que muestra la pantalla.
- **Solución final y por qué es mejor:** se aplicó, filtrando en SQL las licencias revocadas y obteniendo el código de la clave comprada. Se pasa de 4N+1 consultas a 1, y el tiempo de carga deja de crecer con el número de operaciones.

### O-3. Proceso de caducidades: un UPDATE por alquiler en cada apertura de la biblioteca

- **Problema:** cada vez que un cliente abría su biblioteca se cargaban los alquileres vencidos de todos los clientes y se lanzaba un UPDATE por cada uno, sin índice en la fecha límite.
- **Propuesta de la IA:** suspender con una sola sentencia UPDATE, cargar solo los que superan la cortesía para revocarlos, crear el índice idx_alquiler_estado_fecha y ejecutar el proceso en segundo plano cada 15 minutos.
- **Solución final y por qué es mejor:** se aplicó todo, con cada revocación en su propia transacción para que un fallo no bloquee las demás. La suspensión pasa de N+1 sentencias a 1, la consulta usa el índice y la revocación ya no depende de que el cliente abra la aplicación (RF-07). Se corrigió también que se revocaba a los 4 días en lugar de "más de 3".
