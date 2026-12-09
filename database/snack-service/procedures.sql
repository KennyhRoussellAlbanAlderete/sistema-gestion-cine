-- ============================================================
-- Cinema System — Procedimientos almacenados: db_snack
-- Microservicio: snack-service
-- ============================================================

USE db_snacks;

DELIMITER //

-- ────────────────────────────────────────────────────────────
-- sp_top_productos_vendidos
-- Proceso de negocio: ranking de productos de dulcería más
-- vendidos por cantidad e ingresos generados. Solo considera
-- órdenes confirmadas (excluye pendientes/canceladas). Apoya
-- decisiones de inventario y promociones.
-- ────────────────────────────────────────────────────────────
DROP PROCEDURE IF EXISTS sp_top_productos_vendidos//

CREATE PROCEDURE sp_top_productos_vendidos(
    IN p_limite INT
)
BEGIN
    SELECT
        i.snack_product_id,
        i.product_name,
        SUM(i.quantity)              AS unidades_vendidas,
        SUM(i.subtotal)              AS ingresos_generados,
        COUNT(DISTINCT i.snack_order_id) AS ordenes_distintas
    FROM snack_order_items i
    INNER JOIN snack_orders o ON o.id = i.snack_order_id
    WHERE o.status = 'CONFIRMED'
    GROUP BY i.snack_product_id, i.product_name
    ORDER BY unidades_vendidas DESC
    LIMIT p_limite;
END //

-- ────────────────────────────────────────────────────────────
-- sp_productos_stock_critico
-- Proceso de negocio: identifica productos con stock por
-- debajo de un umbral, para alertar reabastecimiento antes
-- de quedarse sin inventario.
-- ────────────────────────────────────────────────────────────
DROP PROCEDURE IF EXISTS sp_productos_stock_critico//

CREATE PROCEDURE sp_productos_stock_critico(
    IN p_umbral INT
)
BEGIN
    SELECT
        id,
        name,
        category,
        stock,
        price
    FROM snack_products
    WHERE stock <= p_umbral
      AND status = 'ACTIVE'
    ORDER BY stock ASC;
END //

-- ────────────────────────────────────────────────────────────
-- sp_ventas_por_categoria
-- Proceso de negocio: ingresos de dulcería agrupados por
-- categoría (BEBIDA, COMIDA, DULCE, COMBO). Apoya análisis de
-- qué tipo de producto genera más ingresos.
-- ────────────────────────────────────────────────────────────
DROP PROCEDURE IF EXISTS sp_ventas_por_categoria//

CREATE PROCEDURE sp_ventas_por_categoria()
BEGIN
    SELECT
        p.category,
        SUM(i.quantity)          AS unidades_vendidas,
        SUM(i.subtotal)          AS ingresos_categoria
    FROM snack_order_items i
    INNER JOIN snack_orders o ON o.id = i.snack_order_id
    INNER JOIN snack_products p ON p.id = i.snack_product_id
    WHERE o.status = 'CONFIRMED'
    GROUP BY p.category
    ORDER BY ingresos_categoria DESC;
END //

DELIMITER ;

-- ============================================================
-- Ejemplos de uso:
-- CALL sp_top_productos_vendidos(5);
-- CALL sp_productos_stock_critico(10);
-- CALL sp_ventas_por_categoria();
-- ============================================================
