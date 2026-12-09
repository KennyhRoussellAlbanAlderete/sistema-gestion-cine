-- ============================================================
-- Cinema System — Datos de prueba: db_access
-- Microservicio: access-service
-- ============================================================
-- Coherente con db_ticket.sql: los tickets 1, 5, 10, 13 están
-- en estado USED, así que aquí se registra la validación que
-- los marcó como tales.
-- ============================================================
USE db_access;

DELETE FROM access_logs WHERE ticket_id BETWEEN 1 AND 19;

INSERT INTO access_logs
(ticket_id, movie_title, room, seat, username, validated_by,
 validated_at, status, denial_reason) VALUES

-- Accesos concedidos (coinciden con tickets en estado USED)
(1,  'The Dark Knight', 'Sala 1', 'A1', 'cliente1', 'portero1', '2026-06-05 18:50:00', 'GRANTED', NULL),
(5,  'Interestelar',    'Sala 2', 'B2', 'cliente2', 'portero2', '2026-06-06 20:20:00', 'GRANTED', NULL),
(10, 'John Wick 4',     'Sala 1', 'D2', 'cliente1', 'portero1', '2026-06-10 20:55:00', 'GRANTED', NULL),
(13, 'Spider-Man: Across the Spider-Verse', 'Sala VIP', 'V3', 'cliente1', 'portero2', '2026-06-12 17:55:00', 'GRANTED', NULL),

-- Accesos denegados (intentos sobre boletos ya usados o cancelados)
(1,  'The Dark Knight', 'Sala 1', 'A1', 'cliente1', 'portero1', '2026-06-05 19:05:00', 'DENIED', 'El boleto ya fue utilizado anteriormente'),
(8,  'Coco',             'Sala 3', 'C3', 'cliente1', 'portero2', '2026-06-08 15:50:00', 'DENIED', 'El boleto está cancelado');

SELECT id, movie_title, seat, username, validated_by, status, denial_reason
FROM access_logs ORDER BY id;
