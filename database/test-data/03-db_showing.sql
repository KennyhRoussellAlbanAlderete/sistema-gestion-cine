-- ============================================================
-- Cinema System — Datos de prueba: db_showing
-- Microservicio: showing-service
-- ============================================================
USE db_showings;

DELETE FROM showings WHERE movie_id BETWEEN 1 AND 5;

-- capacity = 10 en todas para simplificar la demo de asientos
-- available_seats se ajusta más abajo según los boletos vendidos
INSERT INTO showings
(id, movie_id, movie_title, room, show_date, show_time,
 capacity, available_seats, price, status) VALUES
(1, 1, 'The Dark Knight', 'Sala 1', '2026-06-05', '19:00:00', 10, 10, 18.00, 'SCHEDULED'),
(2, 2, 'Interestelar',    'Sala 2', '2026-06-06', '20:30:00', 10, 10, 20.00, 'SCHEDULED'),
(3, 3, 'Coco',            'Sala 3', '2026-06-08', '16:00:00', 10, 10, 15.00, 'SCHEDULED'),
(4, 4, 'John Wick 4',     'Sala 1', '2026-06-10', '21:00:00', 10, 10, 18.00, 'SCHEDULED'),
(5, 5, 'Spider-Man: Across the Spider-Verse', 'Sala VIP', '2026-06-12', '18:00:00', 10, 10, 25.00, 'SCHEDULED'),
(6, 1, 'The Dark Knight', 'Sala 2', '2026-06-14', '22:00:00', 10, 10, 18.00, 'SCHEDULED'),
(7, 2, 'Interestelar',    'Sala 1', '2026-06-16', '19:30:00', 10, 10, 20.00, 'SCHEDULED'),
(8, 4, 'John Wick 4',     'Sala VIP', '2026-06-18', '20:00:00', 10, 10, 25.00, 'SCHEDULED');

ALTER TABLE showings AUTO_INCREMENT = 9;

SELECT id, movie_title, room, show_date, show_time, capacity, available_seats, price
FROM showings ORDER BY id;

-- ============================================================
-- NOTA: available_seats se ajusta manualmente aquí para reflejar
-- los boletos vendidos en 04-db_ticket.sql (ya que cada servicio
-- tiene su propia base de datos y no hay transacción distribuida
-- entre showing-service y ticket-service en este script de carga
-- masiva). En producción esto lo hace automáticamente Feign al
-- comprar cada boleto vía reserveSeat().
-- ============================================================
UPDATE showings SET available_seats = 7 WHERE id = 1; -- 3 vendidos
UPDATE showings SET available_seats = 8 WHERE id = 2; -- 2 vendidos
UPDATE showings SET available_seats = 8 WHERE id = 3; -- 2 vendidos (1 cancelado no descuenta)
UPDATE showings SET available_seats = 8 WHERE id = 4; -- 2 vendidos
UPDATE showings SET available_seats = 7 WHERE id = 5; -- 3 vendidos
UPDATE showings SET available_seats = 8 WHERE id = 6; -- 2 vendidos
UPDATE showings SET available_seats = 8 WHERE id = 7; -- 2 vendidos
UPDATE showings SET available_seats = 8 WHERE id = 8; -- 2 vendidos

SELECT id, movie_title, room, capacity, available_seats FROM showings ORDER BY id;
