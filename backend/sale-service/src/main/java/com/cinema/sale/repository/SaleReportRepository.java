package com.cinema.sale.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Map;

/**
 * Acceso a procedimientos almacenados de la base de datos.
 * A diferencia de SaleRepository (JPA, usado para los CRUD),
 * este repositorio invoca directamente procedimientos SQL
 * para procesos de negocio (reportes) — requisito del proyecto
 * final: "procesos empresariales, no solamente CRUDS".
 */
@Repository
public class SaleReportRepository {

    private final JdbcTemplate jdbcTemplate;

    public SaleReportRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // Invoca sp_reporte_ingresos_periodo(fecha_inicio, fecha_fin)
    public Map<String, Object> getReporteIngresosPeriodo(
            LocalDate fechaInicio, LocalDate fechaFin) {
        String sql = "CALL sp_reporte_ingresos_periodo(?, ?)";
        return jdbcTemplate.queryForMap(sql, fechaInicio, fechaFin);
    }

    // Invoca sp_ranking_cajeros(fecha_inicio, fecha_fin)
    public java.util.List<Map<String, Object>> getRankingCajeros(
            LocalDate fechaInicio, LocalDate fechaFin) {
        String sql = "CALL sp_ranking_cajeros(?, ?)";
        return jdbcTemplate.queryForList(sql, fechaInicio, fechaFin);
    }

    // Invoca sp_ingresos_diarios_periodo(fecha_inicio, fecha_fin)
    public java.util.List<Map<String, Object>> getIngresosDiarios(
            LocalDate fechaInicio, LocalDate fechaFin) {
        String sql = "CALL sp_ingresos_diarios_periodo(?, ?)";
        return jdbcTemplate.queryForList(sql, fechaInicio, fechaFin);
    }
}
