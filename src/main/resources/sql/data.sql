-- =====================================================================
-- Datos de prueba: catálogo y claves de activación ficticias.
-- Los usuarios NO están aquí: se insertan desde SchemaInitializer
-- con su hash BCrypt generado al crear la BBDD (RNF-01).
-- =====================================================================

-- 1. Catálogo de Videojuegos
INSERT INTO videojuegos (titulo, genero, pegi, sinopsis, precio_venta, precio_alquiler_semana, activo) VALUES
('The Witcher 3: Wild Hunt', 'RPG', 18, 'Geralt de Rivia, cazador de monstruos a sueldo, emprende un viaje para hallar a la niña de la profecía en un mundo devastado por la guerra.', 29.99, 4.50, TRUE),
('Elden Ring', 'Acción / RPG', 16, 'Levántate, Sinluz, y déjate guiar por la gracia para esgrimir el poder del Círculo de Elden y convertirte en el Señor del Círculo en las Tierras Intermedias.', 59.99, 7.00, TRUE),
('Hollow Knight', 'Metroidvania', 7, 'Forja tu propio camino en Hallownest. Una aventura épica y sombría a través de un reino en ruinas habitado por insectos y héroes.', 14.99, 2.50, TRUE),
('Cyberpunk 2077', 'RPG / Acción', 18, 'Aventura de acción de mundo abierto ambientada en la megalópolis de Night City, obsesionada con el poder, el glamur y la modificación corporal.', 49.99, 6.00, TRUE),
('Celeste', 'Plataformas', 7, 'Ayuda a Madeline a sobrevivir a sus demonios internos en su viaje a la cima de la montaña Celeste en este desafiante plataformas.', 19.99, 3.00, TRUE),
('Stardew Valley', 'Simulación / Rol', 3, 'Acabas de heredar la vieja parcela agrícola de tu abuelo de Stardew Valley. Decídete a empezar una nueva vida en el campo.', 13.99, 2.00, TRUE),
('Baldur''s Gate 3', 'RPG por turnos', 18, 'Reúne a tu grupo y regresa a los Reinos Olvidados en una historia de compañerismo, traición, sacrificio y supervivencia.', 59.99, 7.50, TRUE);

-- 2. Lotes de Claves Digitales de Activación
-- The Witcher 3 (id: 1)
INSERT INTO claves_digitales (videojuego_id, codigo_activacion, estado) VALUES
(1, 'W3-ABCD-1111-WXYZ', 'DISPONIBLE'),
(1, 'W3-ABCD-2222-WXYZ', 'DISPONIBLE'),
(1, 'W3-ABCD-3333-WXYZ', 'DISPONIBLE');

-- Elden Ring (id: 2)
INSERT INTO claves_digitales (videojuego_id, codigo_activacion, estado) VALUES
(2, 'ER-ELDN-0001-RING', 'DISPONIBLE'),
(2, 'ER-ELDN-0002-RING', 'DISPONIBLE');

-- Hollow Knight (id: 3)
INSERT INTO claves_digitales (videojuego_id, codigo_activacion, estado) VALUES
(3, 'HK-VOID-7771-SOUL', 'DISPONIBLE'),
(3, 'HK-VOID-7772-SOUL', 'DISPONIBLE');

-- Cyberpunk 2077 (id: 4)
INSERT INTO claves_digitales (videojuego_id, codigo_activacion, estado) VALUES
(4, 'CP-NIGH-2077-CHIP', 'DISPONIBLE');

-- Celeste (id: 5)
INSERT INTO claves_digitales (videojuego_id, codigo_activacion, estado) VALUES
(5, 'CL-MTCL-5551-STRA', 'DISPONIBLE');

-- Stardew Valley (id: 6)
INSERT INTO claves_digitales (videojuego_id, codigo_activacion, estado) VALUES
(6, 'SV-FARM-9991-CROP', 'DISPONIBLE'),
(6, 'SV-FARM-9992-CROP', 'DISPONIBLE');

-- Baldur's Gate 3 (id: 7) - Inicialmente con stock limitado para testear reservas FIFO
INSERT INTO claves_digitales (videojuego_id, codigo_activacion, estado) VALUES
(7, 'BG-GATE-3331-TAD1', 'DISPONIBLE');
