-- ============================================================
-- Cinema System — Datos de prueba: db_audit
-- Microservicio: audit-service
-- ============================================================
-- Estos registros simulan eventos que en operación real llegan
-- vía Kafka desde cada microservicio. Se insertan manualmente
-- aquí únicamente para que la pantalla de Auditoría tenga
-- contenido representativo desde el primer arranque del sistema.
-- ============================================================
USE db_audit;

DELETE FROM audit_logs WHERE service IN (
    'auth-service','movie-service','showing-service',
    'ticket-service','snack-service','sale-service','access-service'
);

INSERT INTO audit_logs
(service, entity, entity_id, action, performed_by, details, occurred_at, recorded_at) VALUES

('auth-service',    'User',        '1',  'CREATE', 'admin',     'Registro de nuevo usuario con rol ADMIN',          '2026-06-01 08:00:00', '2026-06-01 08:00:00'),
('auth-service',    'User',        '6',  'CREATE', 'admin',     'Registro de nuevo usuario con rol CLIENT',         '2026-06-01 08:05:00', '2026-06-01 08:05:00'),

('movie-service',   'Movie',       '1',  'CREATE', 'admin',     'Película creada: The Dark Knight',                 '2026-06-01 09:00:00', '2026-06-01 09:00:00'),
('movie-service',   'Movie',       '5',  'CREATE', 'admin',     'Película creada: Spider-Man: Across the Spider-Verse','2026-06-01 09:10:00', '2026-06-01 09:10:00'),

('showing-service', 'Showing',     '1',  'CREATE', 'admin',     'Función creada: The Dark Knight - Sala 1',         '2026-06-02 10:00:00', '2026-06-02 10:00:00'),
('showing-service', 'Showing',     '5',  'CREATE', 'admin',     'Función creada: Spider-Man: Across the Spider-Verse - Sala VIP', '2026-06-02 10:30:00', '2026-06-02 10:30:00'),

('ticket-service',  'Ticket',      '1',  'CREATE', 'cliente1',  'Boleto comprado: The Dark Knight - asiento A1',    '2026-06-04 10:15:00', '2026-06-04 10:15:00'),
('ticket-service',  'Ticket',      '8',  'UPDATE', 'cliente1',  'Boleto cancelado: asiento C3',                     '2026-06-07 15:10:00', '2026-06-07 15:10:00'),

('snack-service',   'SnackProduct','1',  'CREATE', 'admin',     'Producto creado: Combo Grande',                    '2026-06-01 09:30:00', '2026-06-01 09:30:00'),
('snack-service',   'SnackOrder',  '1',  'CREATE', 'cliente1',  'Orden creada - total S/33.00',                     '2026-06-04 10:16:00', '2026-06-04 10:16:00'),
('snack-service',   'SnackOrder',  '1',  'UPDATE', 'cliente1',  'Orden confirmada (consolidada como venta)',        '2026-06-04 10:17:00', '2026-06-04 10:17:00'),

('sale-service',    'Sale',        '1',  'CREATE', 'cajero1',   'Venta registrada por cajero1 - total S/51.00',     '2026-06-04 10:17:00', '2026-06-04 10:17:00'),
('sale-service',    'Sale',        '6',  'CREATE', 'cajero1',   'Venta registrada por cajero1 - total S/57.00',     '2026-06-07 14:01:00', '2026-06-07 14:01:00'),

('access-service',  'AccessLog',   '1',  'CREATE', 'portero1',  'Validación de boleto 1 -> GRANTED',                '2026-06-05 18:50:00', '2026-06-05 18:50:00'),
('access-service',  'AccessLog',   '5',  'CREATE', 'portero1',  'Validación de boleto 1 -> DENIED',                 '2026-06-05 19:05:00', '2026-06-05 19:05:00');

SELECT id, service, entity, action, performed_by, occurred_at
FROM audit_logs ORDER BY occurred_at;
