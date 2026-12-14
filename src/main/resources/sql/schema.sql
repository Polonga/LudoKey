-- =====================================================================
-- Esquema relacional (MySQL 8.x / H2 en modo MySQL)
-- Entidades del apartado 6.10 del documento de análisis y diseño.
-- Integridad: PK, FK, UNIQUE (CL-03) y CHECK de dominios y estados.
-- =====================================================================

-- UsuarioSistema: credenciales del rol Administrador
CREATE TABLE IF NOT EXISTS usuarios_sistema (
    id            INT AUTO_INCREMENT PRIMARY KEY,
    username      VARCHAR(50)  NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    rol           VARCHAR(20)  NOT NULL DEFAULT 'ADMIN',
    CONSTRAINT ck_usuarios_rol CHECK (rol IN ('ADMIN'))
);

-- Cliente: jugador registrado
CREATE TABLE IF NOT EXISTS clientes (
    id               INT AUTO_INCREMENT PRIMARY KEY,
    username         VARCHAR(50)  NOT NULL UNIQUE,
    password_hash    VARCHAR(255) NOT NULL,
    email            VARCHAR(100) NOT NULL UNIQUE,
    telefono         VARCHAR(20),
    puntos_fidelidad INT          NOT NULL DEFAULT 0,
    sancionado       BOOLEAN      NOT NULL DEFAULT FALSE,
    CONSTRAINT ck_clientes_puntos CHECK (puntos_fidelidad >= 0)
);

-- Videojuego: catálogo nativo (baja lógica mediante "activo")
CREATE TABLE IF NOT EXISTS videojuegos (
    id                     INT AUTO_INCREMENT PRIMARY KEY,
    titulo                 VARCHAR(150)   NOT NULL UNIQUE,
    genero                 VARCHAR(50)    NOT NULL,
    pegi                   INT            NOT NULL DEFAULT 3,
    sinopsis               TEXT,
    precio_venta           DECIMAL(10, 2) NOT NULL,
    precio_alquiler_semana DECIMAL(10, 2) NOT NULL,
    activo                 BOOLEAN        NOT NULL DEFAULT TRUE,
    CONSTRAINT ck_videojuegos_pegi    CHECK (pegi IN (3, 7, 12, 16, 18)),
    CONSTRAINT ck_videojuegos_venta   CHECK (precio_venta > 0),
    CONSTRAINT ck_videojuegos_alquiler CHECK (precio_alquiler_semana > 0)
);

-- ClaveDigital: inventario de códigos de activación
CREATE TABLE IF NOT EXISTS claves_digitales (
    id                INT AUTO_INCREMENT PRIMARY KEY,
    videojuego_id     INT         NOT NULL,
    codigo_activacion VARCHAR(50) NOT NULL UNIQUE,
    estado            VARCHAR(20) NOT NULL DEFAULT 'DISPONIBLE',
    CONSTRAINT fk_claves_videojuego FOREIGN KEY (videojuego_id) REFERENCES videojuegos (id),
    CONSTRAINT ck_claves_estado CHECK (estado IN ('DISPONIBLE', 'ASIGNADA', 'EN_ALQUILER'))
);
CREATE INDEX idx_claves_juego_estado ON claves_digitales (videojuego_id, estado);

-- Transaccion: cabecera de la operación comercial
CREATE TABLE IF NOT EXISTS transacciones (
    id                 INT AUTO_INCREMENT PRIMARY KEY,
    cliente_id         INT            NOT NULL,
    usuario_sistema_id INT,
    fecha_hora         TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    tipo               VARCHAR(20)    NOT NULL,
    total              DECIMAL(10, 2) NOT NULL,
    CONSTRAINT fk_transacciones_cliente FOREIGN KEY (cliente_id) REFERENCES clientes (id),
    CONSTRAINT fk_transacciones_usuario FOREIGN KEY (usuario_sistema_id) REFERENCES usuarios_sistema (id),
    CONSTRAINT ck_transacciones_tipo  CHECK (tipo IN ('VENTA', 'ALQUILER')),
    CONSTRAINT ck_transacciones_total CHECK (total >= 0)
);

-- LineaTransaccion: detalle de cada videojuego de la operación.
-- clave_digital_id (cambio v2): guarda QUÉ clave se entregó al cliente (RF-06).
CREATE TABLE IF NOT EXISTS lineas_transaccion (
    id               INT AUTO_INCREMENT PRIMARY KEY,
    transaccion_id   INT            NOT NULL,
    videojuego_id    INT            NOT NULL,
    clave_digital_id INT,
    cantidad         INT            NOT NULL DEFAULT 1,
    precio_unitario  DECIMAL(10, 2) NOT NULL,
    CONSTRAINT fk_lineas_transaccion FOREIGN KEY (transaccion_id) REFERENCES transacciones (id),
    CONSTRAINT fk_lineas_videojuego  FOREIGN KEY (videojuego_id) REFERENCES videojuegos (id),
    CONSTRAINT fk_lineas_clave       FOREIGN KEY (clave_digital_id) REFERENCES claves_digitales (id),
    CONSTRAINT ck_lineas_cantidad CHECK (cantidad > 0),
    CONSTRAINT ck_lineas_precio   CHECK (precio_unitario >= 0)
);

-- AlquilerDetalle: entidad satélite 1:1 de la transacción de alquiler
CREATE TABLE IF NOT EXISTS alquiler_detalles (
    id               INT AUTO_INCREMENT PRIMARY KEY,
    transaccion_id   INT            NOT NULL UNIQUE,
    clave_digital_id INT            NOT NULL,
    fecha_limite     TIMESTAMP      NOT NULL,
    recargo_demora   DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    estado_licencia  VARCHAR(20)    NOT NULL DEFAULT 'ACTIVO',
    renovaciones     INT            NOT NULL DEFAULT 0, -- extensiones ya usadas (máximo 1)
    CONSTRAINT fk_alquiler_transaccion FOREIGN KEY (transaccion_id) REFERENCES transacciones (id),
    CONSTRAINT fk_alquiler_clave       FOREIGN KEY (clave_digital_id) REFERENCES claves_digitales (id),
    CONSTRAINT ck_alquiler_estado  CHECK (estado_licencia IN ('ACTIVO', 'SUSPENDIDO', 'REVOCADO')),
    CONSTRAINT ck_alquiler_recargo CHECK (recargo_demora >= 0),
    CONSTRAINT ck_alquiler_renovaciones CHECK (renovaciones >= 0)
);
CREATE INDEX idx_alquiler_estado_fecha ON alquiler_detalles (estado_licencia, fecha_limite);

-- Reserva: lista de espera FIFO.
-- clave_digital_id (cambio v2): clave apartada para el primer cliente de la cola (RN-04).
CREATE TABLE IF NOT EXISTS reservas (
    id               INT AUTO_INCREMENT PRIMARY KEY,
    cliente_id       INT         NOT NULL,
    videojuego_id    INT         NOT NULL,
    clave_digital_id INT,
    fecha_reserva    TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    estado_reserva   VARCHAR(20) NOT NULL DEFAULT 'PENDIENTE',
    CONSTRAINT fk_reservas_cliente    FOREIGN KEY (cliente_id) REFERENCES clientes (id),
    CONSTRAINT fk_reservas_videojuego FOREIGN KEY (videojuego_id) REFERENCES videojuegos (id),
    CONSTRAINT fk_reservas_clave      FOREIGN KEY (clave_digital_id) REFERENCES claves_digitales (id),
    CONSTRAINT ck_reservas_estado CHECK (estado_reserva IN ('PENDIENTE', 'COMPLETADA'))
);
CREATE INDEX idx_reservas_cola ON reservas (videojuego_id, estado_reserva, fecha_reserva);

-- Perfiles guardados ("entrar con un clic", entrega 3 · auditoría SEC-01).
-- Solo se guarda el hash SHA-256 del token; el token en claro está únicamente en el equipo del usuario.
CREATE TABLE IF NOT EXISTS perfiles_guardados (
    id         INT AUTO_INCREMENT PRIMARY KEY,
    username   VARCHAR(50) NOT NULL,
    rol        VARCHAR(20) NOT NULL,
    token_hash CHAR(64)    NOT NULL UNIQUE,
    creado     TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_perfiles_rol CHECK (rol IN ('ADMIN', 'CLIENTE'))
);
