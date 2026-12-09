-- ============================================================
-- Cinema System — Datos de prueba: db_ticket
-- Microservicio: ticket-service
-- ============================================================
-- IDs de usuario referenciados (de db_auth, insertados en orden):
-- 1=admin 2=cajero1 3=cajero2 4=portero1 5=portero2
-- 6=cliente1 7=cliente2 8=cliente3
-- ============================================================
USE db_tickets;

DELETE FROM tickets WHERE showing_id BETWEEN 1 AND 8;

INSERT INTO tickets
(id, showing_id, movie_title, room, show_date, show_time,
 user_id, username, seat, price, status, created_at) VALUES

-- Función 1: The Dark Knight, 05/jun — 3 vendidos, 1 ya USED (validado)
(1, 1, 'The Dark Knight', 'Sala 1', '2026-06-05', '19:00:00', 6, 'cliente1', 'A1', 18.00, 'USED',   '2026-06-04 10:15:00'),
(2, 1, 'The Dark Knight', 'Sala 1', '2026-06-05', '19:00:00', 7, 'cliente2', 'A2', 18.00, 'ACTIVE', '2026-06-04 11:30:00'),
(3, 1, 'The Dark Knight', 'Sala 1', '2026-06-05', '19:00:00', 8, 'cliente3', 'A3', 18.00, 'ACTIVE', '2026-06-04 12:00:00'),

-- Función 2: Interestelar, 06/jun — 2 vendidos
(4, 2, 'Interestelar', 'Sala 2', '2026-06-06', '20:30:00', 6, 'cliente1', 'B1', 20.00, 'ACTIVE', '2026-06-05 09:00:00'),
(5, 2, 'Interestelar', 'Sala 2', '2026-06-06', '20:30:00', 7, 'cliente2', 'B2', 20.00, 'USED',   '2026-06-05 09:45:00'),

-- Función 3: Coco, 08/jun — 4 vendidos (familia), 1 cancelado
(6, 3, 'Coco', 'Sala 3', '2026-06-08', '16:00:00', 8, 'cliente3', 'C1', 15.00, 'ACTIVE',    '2026-06-07 14:00:00'),
(7, 3, 'Coco', 'Sala 3', '2026-06-08', '16:00:00', 8, 'cliente3', 'C2', 15.00, 'ACTIVE',    '2026-06-07 14:00:00'),
(8, 3, 'Coco', 'Sala 3', '2026-06-08', '16:00:00', 6, 'cliente1', 'C3', 15.00, 'CANCELLED', '2026-06-07 15:10:00'),

-- Función 4: John Wick 4, 10/jun — 2 vendidos
(9,  4, 'John Wick 4', 'Sala 1', '2026-06-10', '21:00:00', 7, 'cliente2', 'D1', 18.00, 'ACTIVE', '2026-06-09 18:00:00'),
(10, 4, 'John Wick 4', 'Sala 1', '2026-06-10', '21:00:00', 6, 'cliente1', 'D2', 18.00, 'USED',   '2026-06-09 18:05:00'),

-- Función 5: Spider-Verse VIP, 12/jun — 3 vendidos
(11, 5, 'Spider-Man: Across the Spider-Verse', 'Sala VIP', '2026-06-12', '18:00:00', 8, 'cliente3', 'V1', 25.00, 'ACTIVE', '2026-06-11 10:00:00'),
(12, 5, 'Spider-Man: Across the Spider-Verse', 'Sala VIP', '2026-06-12', '18:00:00', 7, 'cliente2', 'V2', 25.00, 'ACTIVE', '2026-06-11 10:30:00'),
(13, 5, 'Spider-Man: Across the Spider-Verse', 'Sala VIP', '2026-06-12', '18:00:00', 6, 'cliente1', 'V3', 25.00, 'USED',   '2026-06-11 11:00:00'),

-- Función 6: The Dark Knight repetición, 14/jun — 2 vendidos
(14, 6, 'The Dark Knight', 'Sala 2', '2026-06-14', '22:00:00', 7, 'cliente2', 'A1', 18.00, 'ACTIVE', '2026-06-13 20:00:00'),
(15, 6, 'The Dark Knight', 'Sala 2', '2026-06-14', '22:00:00', 8, 'cliente3', 'A2', 18.00, 'ACTIVE', '2026-06-13 20:10:00'),

-- Función 7: Interestelar repetición, 16/jun — 2 vendidos
(16, 7, 'Interestelar', 'Sala 1', '2026-06-16', '19:30:00', 6, 'cliente1', 'B1', 20.00, 'ACTIVE', '2026-06-15 16:00:00'),
(17, 7, 'Interestelar', 'Sala 1', '2026-06-16', '19:30:00', 8, 'cliente3', 'B2', 20.00, 'ACTIVE', '2026-06-15 16:30:00'),

-- Función 8: John Wick 4 VIP, 18/jun — 2 vendidos
(18, 8, 'John Wick 4', 'Sala VIP', '2026-06-18', '20:00:00', 7, 'cliente2', 'V1', 25.00, 'ACTIVE', '2026-06-17 12:00:00'),
(19, 8, 'John Wick 4', 'Sala VIP', '2026-06-18', '20:00:00', 6, 'cliente1', 'V2', 25.00, 'ACTIVE', '2026-06-17 12:15:00');

ALTER TABLE tickets AUTO_INCREMENT = 20;

-- Bloqueo de asiento: los boletos vigentes ocupan su asiento (índice único función+asiento).
UPDATE tickets SET seat_lock = seat WHERE status <> 'CANCELLED';

SELECT id, movie_title, seat, username, status, price FROM tickets ORDER BY id;
