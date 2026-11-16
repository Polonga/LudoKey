-- =====================================================================
-- Esquema de Base de Datos para Game License Manager
-- Compatible con MySQL 8.x y H2 Database
-- =====================================================================

-- 1. Tabla de Usuarios Administradores del Sistema
CREATE TABLE IF NOT EXISTS usuarios_sistema (
    id INT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    rol VARCHAR(20) NOT NULL DEFAULT 'ADMIN'
);

-- 2. Tabla de Clientes
CREATE TABLE IF NOT EXISTS clientes (
    id INT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    email VARCHAR(100) NOT NULL UNIQUE,
    telefono VARCHAR(20),
    puntos_fidelidad INT NOT NULL DEFAULT 0,
    sancionado BOOLEAN NOT NULL DEFAULT FALSE
);

-- 3. Tabla de Videojuegos (Catálogo nativo)
CREATE TABLE IF NOT EXISTS videojuegos (
    id INT AUTO_INCREMENT PRIMARY KEY,
    titulo VARCHAR(150) NOT NULL UNIQUE,
    genero VARCHAR(50) NOT NULL,
    pegi INT NOT NULL DEFAULT 3,
    sinopsis TEXT,
    precio_venta DECIMAL(10, 2) NOT NULL,
    precio_alquiler_semana DECIMAL(10, 2) NOT NULL,
    activo BOOLEAN NOT NULL DEFAULT TRUE
);

-- 4. Tabla de Claves Digitales de Activación
CREATE TABLE IF NOT EXISTS claves_digitales (
    id INT AUTO_INCREMENT PRIMARY KEY,
    videojuego_id INT NOT NULL,
    codigo_activacion VARCHAR(50) NOT NULL UNIQUE,
    estado VARCHAR(20) NOT NULL DEFAULT 'DISPONIBLE', -- 'DISPONIBLE', 'ASIGNADA', 'EN_ALQUILER'
    CONSTRAINT fk_claves_videojuego FOREIGN KEY (videojuego_id) REFERENCES videojuegos(id) ON DELETE CASCADE
);

-- 5. Tabla Cabecera de Transacciones
CREATE TABLE IF NOT EXISTS transacciones (
    id INT AUTO_INCREMENT PRIMARY KEY,
    cliente_id INT NOT NULL,
    usuario_sistema_id INT,
    fecha_hora TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    tipo VARCHAR(20) NOT NULL, -- 'VENTA', 'ALQUILER'
    total DECIMAL(10, 2) NOT NULL,
    CONSTRAINT fk_transacciones_cliente FOREIGN KEY (cliente_id) REFERENCES clientes(id),
    CONSTRAINT fk_transacciones_usuario FOREIGN KEY (usuario_sistema_id) REFERENCES usuarios_sistema(id)
);

-- 6. Tabla de Líneas de Detalle de Transacción
CREATE TABLE IF NOT EXISTS lineas_transaccion (
    id INT AUTO_INCREMENT PRIMARY KEY,
    transaccion_id INT NOT NULL,
    videojuego_id INT NOT NULL,
    cantidad INT NOT NULL DEFAULT 1,
    precio_unitario DECIMAL(10, 2) NOT NULL,
    CONSTRAINT fk_lineas_transaccion FOREIGN KEY (transaccion_id) REFERENCES transacciones(id) ON DELETE CASCADE,
    CONSTRAINT fk_lineas_videojuego FOREIGN KEY (videojuego_id) REFERENCES videojuegos(id)
);

-- 7. Tabla Satélite para Detalles de Alquiler Temporal (Relación 1:1 con Transacción)
CREATE TABLE IF NOT EXISTS alquiler_detalles (
    id INT AUTO_INCREMENT PRIMARY KEY,
    transaccion_id INT NOT NULL UNIQUE,
    clave_digital_id INT NOT NULL,
    fecha_limite TIMESTAMP NOT NULL,
    recargo_demora DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    estado_licencia VARCHAR(20) NOT NULL DEFAULT 'ACTIVO', -- 'ACTIVO', 'SUSPENDIDO', 'REVOCADO'
    CONSTRAINT fk_alquiler_transaccion FOREIGN KEY (transaccion_id) REFERENCES transacciones(id) ON DELETE CASCADE,
    CONSTRAINT fk_alquiler_clave FOREIGN KEY (clave_digital_id) REFERENCES claves_digitales(id)
);

-- 8. Tabla de Cola de Reservas (Lista de espera FIFO)
CREATE TABLE IF NOT EXISTS reservas (
    id INT AUTO_INCREMENT PRIMARY KEY,
    cliente_id INT NOT NULL,
    videojuego_id INT NOT NULL,
    fecha_reserva TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    estado_reserva VARCHAR(20) NOT NULL DEFAULT 'PENDIENTE', -- 'PENDIENTE', 'COMPLETADA', 'CANCELADA'
    CONSTRAINT fk_reservas_cliente FOREIGN KEY (cliente_id) REFERENCES clientes(id) ON DELETE CASCADE,
    CONSTRAINT fk_reservas_videojuego FOREIGN KEY (videojuego_id) REFERENCES videojuegos(id) ON DELETE CASCADE
);
