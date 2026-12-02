# Modelo de datos

Esquema físico: [`src/main/resources/sql/schema.sql`](../../src/main/resources/sql/schema.sql) (MySQL 8.x; también se ejecuta tal cual en H2 en modo MySQL).

## Diagrama entidad-relación

```mermaid
erDiagram
    VIDEOJUEGOS ||--o{ CLAVES_DIGITALES : "tiene"
    CLIENTES ||--o{ TRANSACCIONES : "realiza"
    USUARIOS_SISTEMA |o--o{ TRANSACCIONES : "registra"
    TRANSACCIONES ||--|{ LINEAS_TRANSACCION : "contiene"
    VIDEOJUEGOS ||--o{ LINEAS_TRANSACCION : "referenciado en"
    CLAVES_DIGITALES |o--o{ LINEAS_TRANSACCION : "clave entregada (v2)"
    TRANSACCIONES ||--o| ALQUILER_DETALLES : "alquiler 1:1"
    CLAVES_DIGITALES ||--o{ ALQUILER_DETALLES : "clave alquilada"
    CLIENTES ||--o{ RESERVAS : "se apunta"
    VIDEOJUEGOS ||--o{ RESERVAS : "cola FIFO"
    CLAVES_DIGITALES |o--o| RESERVAS : "clave apartada (v2)"

    USUARIOS_SISTEMA { int id PK
        varchar username UK
        varchar password_hash
        varchar rol "ADMIN" }
    CLIENTES { int id PK
        varchar username UK
        varchar password_hash
        varchar email UK
        varchar telefono
        int puntos_fidelidad "CHECK >= 0"
        boolean sancionado }
    VIDEOJUEGOS { int id PK
        varchar titulo UK
        varchar genero
        int pegi "3/7/12/16/18"
        text sinopsis
        decimal precio_venta "> 0"
        decimal precio_alquiler_semana "> 0"
        boolean activo "baja lógica" }
    CLAVES_DIGITALES { int id PK
        int videojuego_id FK
        varchar codigo_activacion UK
        varchar estado "DISPONIBLE/ASIGNADA/EN_ALQUILER" }
    TRANSACCIONES { int id PK
        int cliente_id FK
        int usuario_sistema_id FK
        timestamp fecha_hora
        varchar tipo "VENTA/ALQUILER"
        decimal total }
    LINEAS_TRANSACCION { int id PK
        int transaccion_id FK
        int videojuego_id FK
        int clave_digital_id FK "v2"
        int cantidad "uds. o semanas"
        decimal precio_unitario }
    ALQUILER_DETALLES { int id PK
        int transaccion_id FK,UK
        int clave_digital_id FK
        timestamp fecha_limite
        decimal recargo_demora "acumulado"
        varchar estado_licencia "ACTIVO/SUSPENDIDO/REVOCADO"
        int renovaciones "v2, máx. 1" }
    RESERVAS { int id PK
        int cliente_id FK
        int videojuego_id FK
        int clave_digital_id FK "v2"
        timestamp fecha_reserva
        varchar estado_reserva "PENDIENTE/COMPLETADA" }
```

## Cambios respecto al modelo de la versión 1

| Cambio | Motivo |
|---|---|
| `lineas_transaccion.clave_digital_id` (nullable) | RF-06 dice "asignándole una clave única de inventario", pero el modelo v1 no guardaba **qué** clave se entregaba en una compra, así que el cliente no podía volver a consultarla. |
| `reservas.clave_digital_id` (nullable) | RN-04: la clave liberada se aparta para el primero de la cola y queda bloqueada para el público hasta que ese cliente la compre o la alquile. |
| `alquiler_detalles.renovaciones` | RN-07: cuenta las extensiones usadas (solo se permite 1). |
| Restricciones `CHECK` | Garantizan en la propia BBDD los dominios del documento (estados, PEGI, precios > 0, puntos ≥ 0), aunque falle la validación de la aplicación. |
| Sin `ON DELETE CASCADE` | Solo hay baja lógica. Borrar en cascada claves o transacciones haría perder el historial de ventas. |
| Índices `idx_claves_juego_estado`, `idx_alquiler_estado_fecha`, `idx_reservas_cola` | Acelerar el cálculo del stock, el proceso de caducidades y la cola FIFO (optimizaciones O-1 y O-3). |
| `estado_reserva`: solo `PENDIENTE` y `COMPLETADA` | El código tenía además un estado `CANCELADA` que no aparece en el documento ni se usaba. |
