-- ============================================================
-- Cinema System — Procedimientos almacenados: db_access
-- Microservicio: access-service
-- ============================================================

USE db_access;

DELIMITER //

-- ────────────────────────────────────────────────────────────
-- sp_estadisticas_validador
-- Proceso de negocio: resumen de desempeño por validador
-- (portero) — accesos concedidos vs denegados y tasa de
-- efectividad. Apoya supervisión del personal de control de
-- acceso.
-- ────────────────────────────────────────────────────────────
DROP PROCEDURE IF EXISTS sp_estadisticas_validador//

CREATE PROCEDURE sp_estadisticas_validador()
BEGIN
    SELECT
        validated_by,
        COUNT(*)                                                   AS total_validaciones,
        SUM(CASE WHEN status = 'GRANTED' THEN 1 ELSE 0 END)        AS accesos_concedidos,
        SUM(CASE WHEN status = 'DENIED' THEN 1 ELSE 0 END)         AS accesos_denegados,
        ROUND(
            (SUM(CASE WHEN status = 'GRANTED' THEN 1 ELSE 0 END)
             / COUNT(*)) * 100, 2
        )                                                           AS tasa_aprobacion
    FROM access_logs
    GROUP BY validated_by
    ORDER BY total_validaciones DESC;
END //

-- ────────────────────────────────────────────────────────────
-- sp_motivos_denegacion_frecuentes
-- Proceso de negocio: agrupa los motivos de denegación de
-- acceso más comunes. Apoya identificar problemas recurrentes
-- (boletos duplicados, vencidos, cancelados, etc.).
-- ────────────────────────────────────────────────────────────
DROP PROCEDURE IF EXISTS sp_motivos_denegacion_frecuentes//

CREATE PROCEDURE sp_motivos_denegacion_frecuentes()
BEGIN
    SELECT
        denial_reason,
        COUNT(*) AS ocurrencias
    FROM access_logs
    WHERE status = 'DENIED'
      AND denial_reason IS NOT NULL
    GROUP BY denial_reason
    ORDER BY ocurrencias DESC;
END //

-- ────────────────────────────────────────────────────────────
-- sp_accesos_por_sala
-- Proceso de negocio: cantidad de accesos validados por sala,
-- en un rango de fechas. Apoya análisis de afluencia física
-- por sala de cine.
-- ────────────────────────────────────────────────────────────
DROP PROCEDURE IF EXISTS sp_accesos_por_sala//

CREATE PROCEDURE sp_accesos_por_sala(
    IN p_fecha_inicio DATETIME,
    IN p_fecha_fin DATETIME
)
BEGIN
    SELECT
        room,
        COUNT(*)                                              AS total_validaciones,
        SUM(CASE WHEN status = 'GRANTED' THEN 1 ELSE 0 END)   AS accesos_concedidos
    FROM access_logs
    WHERE validated_at BETWEEN p_fecha_inicio AND p_fecha_fin
    GROUP BY room
    ORDER BY total_validaciones DESC;
END //

DELIMITER ;

-- ============================================================
-- Ejemplos de uso:
-- CALL sp_estadisticas_validador();
-- CALL sp_motivos_denegacion_frecuentes();
-- CALL sp_accesos_por_sala('2026-06-01 00:00:00', '2026-06-30 23:59:59');
-- ============================================================
