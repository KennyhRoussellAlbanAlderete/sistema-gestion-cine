-- ============================================================
-- Cinema System — Procedimientos almacenados: db_showing
-- Microservicio: showing-service
-- ============================================================

USE db_showings;

DELIMITER //

-- ────────────────────────────────────────────────────────────
-- sp_funciones_mayor_ocupacion
-- Proceso de negocio: calcula el porcentaje de ocupación de
-- cada función (asientos vendidos / capacidad total) para
-- identificar las funciones más exitosas. Útil para decisiones
-- de programación de salas y horarios.
-- ────────────────────────────────────────────────────────────
DROP PROCEDURE IF EXISTS sp_funciones_mayor_ocupacion//

CREATE PROCEDURE sp_funciones_mayor_ocupacion(
    IN p_limite INT
)
BEGIN
    SELECT
        id,
        movie_title,
        room,
        show_date,
        show_time,
        capacity,
        available_seats,
        (capacity - available_seats)                              AS asientos_vendidos,
        ROUND(
            ((capacity - available_seats) / capacity) * 100, 2
        )                                                          AS porcentaje_ocupacion
    FROM showings
    WHERE status = 'SCHEDULED'
    ORDER BY porcentaje_ocupacion DESC
    LIMIT p_limite;
END //

-- ────────────────────────────────────────────────────────────
-- sp_peliculas_mas_programadas
-- Proceso de negocio: cuenta cuántas funciones tiene programada
-- cada película y su ocupación promedio. Apoya decisiones de
-- qué películas mantener o retirar de cartelera.
-- ────────────────────────────────────────────────────────────
DROP PROCEDURE IF EXISTS sp_peliculas_mas_programadas//

CREATE PROCEDURE sp_peliculas_mas_programadas()
BEGIN
    SELECT
        movie_id,
        movie_title,
        COUNT(*)                                            AS total_funciones,
        SUM(capacity)                                       AS capacidad_total,
        SUM(capacity - available_seats)                     AS total_vendidos,
        ROUND(
            AVG(((capacity - available_seats) / capacity) * 100), 2
        )                                                    AS ocupacion_promedio
    FROM showings
    GROUP BY movie_id, movie_title
    ORDER BY total_vendidos DESC;
END //

-- ────────────────────────────────────────────────────────────
-- sp_disponibilidad_por_sala
-- Proceso de negocio: resumen de disponibilidad de asientos
-- agrupado por sala, para una fecha específica. Apoya la
-- operación diaria del cine (qué salas tienen cupo).
-- ────────────────────────────────────────────────────────────
DROP PROCEDURE IF EXISTS sp_disponibilidad_por_sala//

CREATE PROCEDURE sp_disponibilidad_por_sala(
    IN p_fecha DATE
)
BEGIN
    SELECT
        room,
        COUNT(*)                       AS funciones_programadas,
        SUM(available_seats)           AS asientos_disponibles_totales,
        SUM(capacity)                  AS capacidad_total
    FROM showings
    WHERE show_date = p_fecha
      AND status = 'SCHEDULED'
    GROUP BY room
    ORDER BY room ASC;
END //

DELIMITER ;

-- ============================================================
-- Ejemplos de uso:
-- CALL sp_funciones_mayor_ocupacion(10);
-- CALL sp_peliculas_mas_programadas();
-- CALL sp_disponibilidad_por_sala('2026-06-20');
-- ============================================================

-- ============================================================
-- CORRECCIÓN DE DATOS: funciones creadas con un bug del
-- frontend (ya corregido) que enviaba availableSeats = 0 en
-- vez de igualarlo a la capacidad. El @PrePersist de Hibernate
-- solo autocompleta este campo cuando llega NULL, no cuando
-- llega 0, así que estas funciones quedaron con 0 asientos
-- disponibles aunque su capacidad sea mayor.
-- ============================================================

-- Verificar funciones afectadas antes de corregir
SELECT id, movie_title, room, capacity, available_seats, status
FROM showings
WHERE available_seats = 0 AND status = 'SCHEDULED';

-- Corregir: igualar available_seats a capacity SOLO en
-- funciones que aún no tienen ningún boleto vendido
-- (si ya hay tickets vendidos, este UPDATE sobreescribiría
-- ventas reales — revisar manualmente antes de ejecutar si
-- la función ya tuvo ventas)
UPDATE showings
SET available_seats = capacity
WHERE available_seats = 0 AND status = 'SCHEDULED';
