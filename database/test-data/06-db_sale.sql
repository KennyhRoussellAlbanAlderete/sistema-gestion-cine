-- ============================================================
-- Cinema System — Datos de prueba: db_sale
-- Microservicio: sale-service
-- ============================================================
USE db_sales;

DELETE FROM sale_tickets WHERE sale_id BETWEEN 1 AND 20;
DELETE FROM sales WHERE id BETWEEN 1 AND 20;

-- ─── VENTAS ─────────────────────────────────────────────
INSERT INTO sales
(id, user_id, username, cashier_id, cashier_name,
 snack_order_id, tickets_total, snacks_total, total, status, created_at) VALUES
(1, 6, 'cliente1', 2, 'cajero1', 1, 18.00, 33.00, 51.00, 'COMPLETED', '2026-06-04 10:17:00'),
(2, 7, 'cliente2', 2, 'cajero1', NULL, 18.00, 0.00, 18.00, 'COMPLETED', '2026-06-04 11:31:00'),
(3, 8, 'cliente3', 3, 'cajero2', NULL, 18.00, 0.00, 18.00, 'COMPLETED', '2026-06-04 12:01:00'),
(4, 6, 'cliente1', 2, 'cajero1', NULL, 20.00, 0.00, 20.00, 'COMPLETED', '2026-06-05 09:01:00'),
(5, 7, 'cliente2', 3, 'cajero2', 2, 20.00, 20.00, 40.00, 'COMPLETED', '2026-06-05 09:46:00'),
(6, 8, 'cliente3', 2, 'cajero1', 3, 30.00, 27.00, 57.00, 'COMPLETED', '2026-06-07 14:01:00'),
(7, 7, 'cliente2', 3, 'cajero2', NULL, 18.00, 0.00, 18.00, 'COMPLETED', '2026-06-09 18:01:00'),
(8, 6, 'cliente1', 2, 'cajero1', NULL, 18.00, 0.00, 18.00, 'COMPLETED', '2026-06-09 18:06:00'),
(9, 8, 'cliente3', 2, 'cajero1', NULL, 25.00, 0.00, 25.00, 'COMPLETED', '2026-06-11 10:01:00'),
(10, 7, 'cliente2', 3, 'cajero2', 4, 25.00, 12.00, 37.00, 'COMPLETED', '2026-06-11 10:31:00'),
(11, 6, 'cliente1', 2, 'cajero1', NULL, 25.00, 0.00, 25.00, 'COMPLETED', '2026-06-11 11:01:00'),
(12, 7, 'cliente2', 3, 'cajero2', NULL, 18.00, 0.00, 18.00, 'COMPLETED', '2026-06-13 20:01:00'),
(13, 8, 'cliente3', 2, 'cajero1', NULL, 18.00, 0.00, 18.00, 'COMPLETED', '2026-06-13 20:11:00'),
(14, 6, 'cliente1', 2, 'cajero1', NULL, 20.00, 0.00, 20.00, 'COMPLETED', '2026-06-15 16:01:00'),
(15, 8, 'cliente3', 3, 'cajero2', NULL, 20.00, 0.00, 20.00, 'COMPLETED', '2026-06-15 16:31:00'),
(16, 7, 'cliente2', 2, 'cajero1', 6, 25.00, 25.00, 50.00, 'COMPLETED', '2026-06-17 12:01:00'),
(17, 6, 'cliente1', 3, 'cajero2', NULL, 25.00, 0.00, 25.00, 'COMPLETED', '2026-06-17 12:16:00');

ALTER TABLE sales AUTO_INCREMENT = 18;

-- ─── TICKETS POR VENTA (tabla @ElementCollection) ──────────
INSERT INTO sale_tickets (sale_id, ticket_id) VALUES
(1, 1),
(2, 2),
(3, 3),
(4, 4),
(5, 5),
(6, 6),
(6, 7),
(7, 9),
(8, 10),
(9, 11),
(10, 12),
(11, 13),
(12, 14),
(13, 15),
(14, 16),
(15, 17),
(16, 18),
(17, 19);

SELECT id, username, cashier_name, tickets_total, snacks_total, total
  FROM sales ORDER BY id;