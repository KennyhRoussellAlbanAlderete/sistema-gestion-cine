-- ============================================================
-- Cinema System — Procedimientos almacenados: db_sale
-- Microservicio: sale-service
-- ============================================================
-- Requiere que las tablas ya existan (creadas automáticamente
-- por Hibernate al levantar el servicio con ddl-auto=update).
-- Ejecutar este script DESPUÉS de levantar sale-service al
-- menos una vez.
-- ============================================================

USE db_sales;

DELIMITER //

-- ────────────────────────────────────────────────────────────
-- sp_reporte_ingresos_periodo
-- Proceso de negocio: reporte financiero por rango de fechas.
-- Devuelve el desglose de ingresos (boletos vs dulcería) y la
-- cantidad de ventas completadas en el período solicitado.
-- Útil para el módulo de Reportes del panel administrativo.
-- ────────────────────────────────────────────────────────────
DROP PROCEDURE IF EXISTS sp_reporte_ingresos_periodo//

CREATE PROCEDURE sp_reporte_ingresos_periodo(
    IN p_fecha_inicio DATE,
    IN p_fecha_fin DATE
)
BEGIN
    SELECT
        COUNT(*)                                   AS total_ventas,
        COALESCE(SUM(tickets_total), 0)             AS ingresos_boletos,
        COALESCE(SUM(snacks_total), 0)              AS ingresos_dulceria,
        COALESCE(SUM(total), 0)                     AS ingresos_totales,
        COALESCE(AVG(total), 0)                      AS ticket_promedio
    FROM sales
    WHERE status = 'COMPLETED'
      AND created_at >= p_fecha_inicio AND created_at < DATE_ADD(p_fecha_fin, INTERVAL 1 DAY);
END //

-- ────────────────────────────────────────────────────────────
-- sp_ingresos_diarios_periodo
-- Proceso de negocio: serie diaria de ingresos para graficar
-- tendencias en el panel de reportes (línea de tiempo).
-- ────────────────────────────────────────────────────────────
DROP PROCEDURE IF EXISTS sp_ingresos_diarios_periodo//

CREATE PROCEDURE sp_ingresos_diarios_periodo(
    IN p_fecha_inicio DATE,
    IN p_fecha_fin DATE
)
BEGIN
    SELECT
        DATE(created_at)                AS fecha,
        COUNT(*)                        AS cantidad_ventas,
        COALESCE(SUM(total), 0)         AS ingreso_dia
    FROM sales
    WHERE status = 'COMPLETED'
      AND created_at >= p_fecha_inicio AND created_at < DATE_ADD(p_fecha_fin, INTERVAL 1 DAY)
    GROUP BY DATE(created_at)
    ORDER BY fecha ASC;
END //

-- ────────────────────────────────────────────────────────────
-- sp_ranking_cajeros
-- Proceso de negocio: ranking de cajeros por monto vendido en
-- un período. Permite evaluar desempeño del personal de venta.
-- ────────────────────────────────────────────────────────────
DROP PROCEDURE IF EXISTS sp_ranking_cajeros//

CREATE PROCEDURE sp_ranking_cajeros(
    IN p_fecha_inicio DATE,
    IN p_fecha_fin DATE
)
BEGIN
    SELECT
        cashier_id,
        cashier_name,
        COUNT(*)                  AS ventas_realizadas,
        COALESCE(SUM(total), 0)   AS monto_total_vendido
    FROM sales
    WHERE status = 'COMPLETED'
      AND created_at >= p_fecha_inicio AND created_at < DATE_ADD(p_fecha_fin, INTERVAL 1 DAY)
    GROUP BY cashier_id, cashier_name
    ORDER BY monto_total_vendido DESC;
END //

DELIMITER ;

-- ============================================================
-- Ejemplos de uso:
-- CALL sp_reporte_ingresos_periodo('2026-06-01', '2026-06-30');
-- CALL sp_ingresos_diarios_periodo('2026-06-01', '2026-06-30');
-- CALL sp_ranking_cajeros('2026-06-01', '2026-06-30');
-- ============================================================
