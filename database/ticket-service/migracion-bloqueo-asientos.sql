-- ============================================================
-- Cinema System — Migración: db_tickets
-- Evita que un mismo asiento se venda dos veces en una función.
--
-- Hibernate (ddl-auto=update) crea la columna seat_lock y el índice
-- único al iniciar ticket-service. Este script hace lo mismo de forma
-- explícita y completa seat_lock en los boletos ya existentes.
-- Ejecutar una sola vez sobre una base creada con la versión anterior.
-- ============================================================

USE db_tickets;

-- 1. Columna de bloqueo (si Hibernate aún no la creó)
SET @existe := (SELECT COUNT(*) FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = 'db_tickets' AND TABLE_NAME = 'tickets' AND COLUMN_NAME = 'seat_lock');
SET @sql := IF(@existe = 0, 'ALTER TABLE tickets ADD COLUMN seat_lock VARCHAR(10) NULL', 'SELECT 1');
PREPARE st FROM @sql; EXECUTE st; DEALLOCATE PREPARE st;

-- 2. Revisar duplicados existentes antes de crear el índice (deben resolverse a mano)
SELECT showing_id, seat, COUNT(*) AS boletos
FROM tickets
WHERE status <> 'CANCELLED'
GROUP BY showing_id, seat
HAVING COUNT(*) > 1;

-- 3. Los boletos vigentes bloquean su asiento; los cancelados quedan en NULL
UPDATE tickets SET seat_lock = seat WHERE status <> 'CANCELLED';
UPDATE tickets SET seat_lock = NULL WHERE status = 'CANCELLED';

-- 4. Índice único (MySQL admite varios NULL, por eso un asiento cancelado se puede revender)
SET @existe := (SELECT COUNT(*) FROM information_schema.STATISTICS
                WHERE TABLE_SCHEMA = 'db_tickets' AND TABLE_NAME = 'tickets'
                  AND INDEX_NAME = 'uk_ticket_funcion_asiento');
SET @sql := IF(@existe = 0,
    'ALTER TABLE tickets ADD CONSTRAINT uk_ticket_funcion_asiento UNIQUE (showing_id, seat_lock)',
    'SELECT 1');
PREPARE st FROM @sql; EXECUTE st; DEALLOCATE PREPARE st;
