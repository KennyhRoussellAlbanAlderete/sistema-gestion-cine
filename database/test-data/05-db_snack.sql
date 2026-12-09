-- ============================================================
-- Cinema System — Datos de prueba: db_snack
-- Microservicio: snack-service
-- ============================================================
USE db_snacks;

DELETE FROM snack_order_items WHERE snack_order_id BETWEEN 1 AND 6;
DELETE FROM snack_orders WHERE id BETWEEN 1 AND 6;
DELETE FROM snack_products WHERE id BETWEEN 1 AND 6;

-- ─── PRODUCTOS ──────────────────────────────────────────────
INSERT INTO snack_products
(id, name, description, price, stock, category, status, image_url) VALUES
(1, 'Combo Grande', 'Canchita grande + bebida grande + dulce', 25.00, 50, 'COMBO', 'ACTIVE',
   'https://images.unsplash.com/photo-1585647347483-22b66260dfff?w=300&h=300&fit=crop&q=80'),

(2, 'Canchita Mediana', 'Canchita mediana salada o dulce', 12.00, 80, 'COMIDA', 'ACTIVE',
   'https://images.unsplash.com/photo-1578849278619-e73505e9610f?w=300&h=300&fit=crop&q=80'),

(3, 'Gaseosa Grande', 'Bebida gaseosa 1L a elección', 8.00, 100, 'BEBIDA', 'ACTIVE',
   'https://images.unsplash.com/photo-1622483767028-3f66f32aef97?w=300&h=300&fit=crop&q=80'),

(4, 'Nachos con Queso', 'Nachos crocantes con queso cheddar', 15.00, 40, 'COMIDA', 'ACTIVE',
   'https://images.unsplash.com/photo-1513456852971-30c0b8199d4d?w=300&h=300&fit=crop&q=80'),

(5, 'Chocolate M&Ms', 'Bolsa individual de chocolates', 7.00, 60, 'DULCE', 'ACTIVE',
   'https://images.unsplash.com/photo-1574297730380-a0dac5ded900?w=300&h=300&fit=crop&q=80'),

(6, 'Agua Mineral', 'Botella de agua mineral 500ml', 5.00, 90, 'BEBIDA', 'ACTIVE',
   'https://images.unsplash.com/photo-1616118132534-381148898bb4?w=300&h=300&fit=crop&q=80');
   
ALTER TABLE snack_products AUTO_INCREMENT = 7;

-- ─── ÓRDENES CONFIRMADAS (consolidadas como venta SNACK o MIXED) ──
-- userId/username referencian a db_auth (6=cliente1, 7=cliente2, 8=cliente3)
INSERT INTO snack_orders (id, user_id, username, total, status, created_at) VALUES
(1, 6, 'cliente1', 33.00, 'CONFIRMED', '2026-06-04 10:16:00'), -- junto a compra de boletos
(2, 7, 'cliente2', 20.00, 'CONFIRMED', '2026-06-06 20:31:00'),
(3, 8, 'cliente3', 27.00, 'CONFIRMED', '2026-06-08 16:02:00'),
(4, 7, 'cliente2', 12.00, 'CONFIRMED', '2026-06-12 18:01:00'),
(5, 6, 'cliente1', 13.00, 'PENDING',   '2026-06-17 09:00:00'), -- orden huérfana, sin venta asociada
(6, 8, 'cliente3', 25.00, 'CONFIRMED', '2026-06-18 20:01:00');

ALTER TABLE snack_orders AUTO_INCREMENT = 7;

-- ─── ITEMS DE CADA ORDEN ────────────────────────────────────
INSERT INTO snack_order_items
(snack_order_id, snack_product_id, product_name, quantity, unit_price, subtotal) VALUES
-- Orden 1: Combo Grande + Gaseosa
(1, 1, 'Combo Grande',    1, 25.00, 25.00),
(1, 3, 'Gaseosa Grande',  1,  8.00,  8.00),
-- Orden 2: Combo Grande
(2, 1, 'Combo Grande',    1, 20.00, 20.00),
-- Orden 3: Nachos + Canchita
(3, 4, 'Nachos con Queso',1, 15.00, 15.00),
(3, 2, 'Canchita Mediana',1, 12.00, 12.00),
-- Orden 4: Canchita Mediana
(4, 2, 'Canchita Mediana',1, 12.00, 12.00),
-- Orden 5: Chocolate + Agua (PENDING, sin confirmar)
(5, 5, 'Chocolate M&Ms',  1,  7.00,  7.00),
(5, 6, 'Agua Mineral',    1,  5.00,  5.00),
-- Orden 6: Combo Grande VIP
(6, 1, 'Combo Grande',    1, 25.00, 25.00);

SELECT id, name, category, price, stock FROM snack_products ORDER BY id;
SELECT id, username, total, status FROM snack_orders ORDER BY id;
