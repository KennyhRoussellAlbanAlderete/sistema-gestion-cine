-- ============================================================
-- Datos de demostración para Docker. Las funciones se generan
-- desde HOY y por 7 días, así la cartelera nunca queda vacía.
-- Contraseña de todos los usuarios: cinema123
-- ============================================================

USE db_auth;
INSERT INTO users (username, password, email, role, enabled) VALUES
('admin',    '$2b$10$66BhNwz6LqP0My8o9fbETOiJosWLvidyz2oN5Rl7Nz7m8NVI/xJjK', 'admin@cinesystem.pe',    'ADMIN',   true),
('cajero1',  '$2b$10$66BhNwz6LqP0My8o9fbETOiJosWLvidyz2oN5Rl7Nz7m8NVI/xJjK', 'cajero1@cinesystem.pe',  'CASHIER', true),
('cajero2',  '$2b$10$66BhNwz6LqP0My8o9fbETOiJosWLvidyz2oN5Rl7Nz7m8NVI/xJjK', 'cajero2@cinesystem.pe',  'CASHIER', true),
('portero1', '$2b$10$66BhNwz6LqP0My8o9fbETOiJosWLvidyz2oN5Rl7Nz7m8NVI/xJjK', 'portero1@cinesystem.pe', 'DOORMAN', true),
('cliente1', '$2b$10$66BhNwz6LqP0My8o9fbETOiJosWLvidyz2oN5Rl7Nz7m8NVI/xJjK', 'cliente1@correo.pe',     'CLIENT',  true),
('cliente2', '$2b$10$66BhNwz6LqP0My8o9fbETOiJosWLvidyz2oN5Rl7Nz7m8NVI/xJjK', 'cliente2@correo.pe',     'CLIENT',  true);

USE db_movies;
INSERT INTO movies (id, title, genre, duration, description, status, image_url) VALUES
(1, 'Horizonte Rojo', 'Acción', 128,
 'Una piloto de rescate tiene doce horas para cruzar una frontera en llamas y sacar a su hermano de una mina cercada.', 'ACTIVE', NULL),
(2, 'La Última Estación', 'Drama', 112,
 'Un jefe de estación de tren a punto de jubilarse recibe, cada noche, a un pasajero que dice venir de su propio pasado.', 'ACTIVE', NULL),
(3, 'Planeta Silencioso', 'Ciencia Ficción', 141,
 'La tripulación de una sonda descubre un mundo donde el sonido no existe y la única forma de hablar es la luz.', 'ACTIVE', NULL),
(4, 'Risas en Barranco', 'Comedia', 98,
 'Tres amigos heredan una peña criolla en quiebra y tienen un fin de semana para convertirla en el local de moda.', 'ACTIVE', NULL),
(5, 'El Faro', 'Suspenso', 105,
 'Un técnico llega a reparar un faro abandonado en la costa sur y encuentra un diario con su propia letra.', 'ACTIVE', NULL),
(6, 'Aventura en los Andes', 'Animación', 94,
 'Una alpaca curiosa y un cóndor con miedo a las alturas emprenden un viaje para devolver el agua a su pueblo.', 'ACTIVE', NULL);

USE db_showings;
-- Plantilla diaria: 12 funciones, sin dos funciones en la misma sala y hora.
INSERT INTO showings (movie_id, movie_title, room, show_date, show_time, capacity, available_seats, price, status)
WITH RECURSIVE dias(d) AS (SELECT 0 UNION ALL SELECT d + 1 FROM dias WHERE d < 6),
plantilla AS (
  SELECT 1 AS movie_id, 'Horizonte Rojo' AS movie_title, 'Sala 1' AS room, '15:30:00' AS show_time, 18.50 AS price
  UNION ALL SELECT 2, 'La Última Estación',    'Sala 1',   '18:00:00', 18.50
  UNION ALL SELECT 1, 'Horizonte Rojo',        'Sala 1',   '20:30:00', 18.50
  UNION ALL SELECT 5, 'El Faro',               'Sala 1',   '23:15:00', 16.00
  UNION ALL SELECT 3, 'Planeta Silencioso',    'Sala 2',   '15:30:00', 18.50
  UNION ALL SELECT 4, 'Risas en Barranco',     'Sala 2',   '18:00:00', 18.50
  UNION ALL SELECT 3, 'Planeta Silencioso',    'Sala 2',   '20:30:00', 18.50
  UNION ALL SELECT 6, 'Aventura en los Andes', 'Sala 3',   '15:30:00', 15.00
  UNION ALL SELECT 6, 'Aventura en los Andes', 'Sala 3',   '18:00:00', 15.00
  UNION ALL SELECT 4, 'Risas en Barranco',     'Sala 3',   '20:30:00', 18.50
  UNION ALL SELECT 5, 'El Faro',               'Sala VIP', '18:00:00', 28.00
  UNION ALL SELECT 2, 'La Última Estación',    'Sala VIP', '20:30:00', 28.00
)
SELECT p.movie_id, p.movie_title, p.room, CURDATE() + INTERVAL dias.d DAY, p.show_time, 80, 80, p.price, 'SCHEDULED'
FROM dias CROSS JOIN plantilla p;

-- Programación automática: con estas plantillas showing-service genera solo, cada hora,
-- las funciones que falten para los próximos 7 días. Así la demo nunca se queda sin cartelera.
INSERT INTO programaciones (movie_id, movie_title, room, dias, show_time, price, capacity, desde, hasta, activa) VALUES
(1, 'Horizonte Rojo',        'Sala 1',   '1,2,3,4,5,6,7', '15:30:00', 18.50, 80, CURDATE() - INTERVAL 1 DAY, NULL, true),
(2, 'La Última Estación',    'Sala 1',   '1,2,3,4,5,6,7', '18:00:00', 18.50, 80, CURDATE() - INTERVAL 1 DAY, NULL, true),
(1, 'Horizonte Rojo',        'Sala 1',   '1,2,3,4,5,6,7', '20:30:00', 18.50, 80, CURDATE() - INTERVAL 1 DAY, NULL, true),
(5, 'El Faro',               'Sala 1',   '5,6',           '23:15:00', 16.00, 80, CURDATE() - INTERVAL 1 DAY, NULL, true),
(3, 'Planeta Silencioso',    'Sala 2',   '1,2,3,4,5,6,7', '15:30:00', 18.50, 80, CURDATE() - INTERVAL 1 DAY, NULL, true),
(4, 'Risas en Barranco',     'Sala 2',   '1,2,3,4,5,6,7', '18:00:00', 18.50, 80, CURDATE() - INTERVAL 1 DAY, NULL, true),
(3, 'Planeta Silencioso',    'Sala 2',   '1,2,3,4,5,6,7', '20:30:00', 18.50, 80, CURDATE() - INTERVAL 1 DAY, NULL, true),
(6, 'Aventura en los Andes', 'Sala 3',   '6,7',           '15:30:00', 15.00, 80, CURDATE() - INTERVAL 1 DAY, NULL, true),
(6, 'Aventura en los Andes', 'Sala 3',   '1,2,3,4,5,6,7', '18:00:00', 15.00, 80, CURDATE() - INTERVAL 1 DAY, NULL, true),
(4, 'Risas en Barranco',     'Sala 3',   '1,2,3,4,5,6,7', '20:30:00', 18.50, 80, CURDATE() - INTERVAL 1 DAY, NULL, true),
(5, 'El Faro',               'Sala VIP', '1,2,3,4,5,6,7', '18:00:00', 28.00, 80, CURDATE() - INTERVAL 1 DAY, NULL, true),
(2, 'La Última Estación',    'Sala VIP', '1,2,3,4,5,6,7', '20:30:00', 28.00, 80, CURDATE() - INTERVAL 1 DAY, NULL, true);

USE db_snacks;
INSERT INTO snack_products (name, description, price, stock, category, status, image_url) VALUES
('Canchita grande',   'Canchita salada recién hecha, balde de 170 g', 16.00, 300, 'COMIDA', 'ACTIVE', NULL),
('Canchita mediana',  'Canchita salada, 110 g',                       12.00, 300, 'COMIDA', 'ACTIVE', NULL),
('Nachos con queso',  'Nachos con salsa de queso cheddar',            14.00, 150, 'COMIDA', 'ACTIVE', NULL),
('Gaseosa 500 ml',    'Gaseosa helada a elección',                     7.00, 400, 'BEBIDA', 'ACTIVE', NULL),
('Agua sin gas',      'Botella de 625 ml',                             4.50, 400, 'BEBIDA', 'ACTIVE', NULL),
('Chocolate con maní','Barra de 45 g',                                 6.50, 200, 'DULCE',  'ACTIVE', NULL),
('Combo pareja',      '1 canchita grande y 2 gaseosas de 500 ml',     34.00, 150, 'COMBO',  'ACTIVE', NULL);
