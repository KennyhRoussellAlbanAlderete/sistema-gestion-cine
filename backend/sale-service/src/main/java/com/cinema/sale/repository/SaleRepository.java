package com.cinema.sale.repository;

import com.cinema.sale.model.Sale;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;

public interface SaleRepository extends JpaRepository<Sale, Integer> {
    List<Sale> findByUserId(Integer userId);
    java.util.Optional<Sale> findByPagoId(Integer pagoId);
    List<Sale> findByCashierId(Integer cashierId);
    List<Sale> findByStatus(String status);
    List<Sale> findAllByOrderByCreatedAtDesc();

    @Query("SELECT SUM(s.total) FROM Sale s WHERE s.status = 'COMPLETED'")
    BigDecimal getTotalRevenue();

    @Query("SELECT COUNT(s) FROM Sale s WHERE s.status = 'COMPLETED'")
    Long getTotalSales();

    /**
     * Ventas completadas que incluyen alguno de estos boletos, con todos sus boletos cargados:
     * se usa desde el listener de Kafka, donde no hay sesión abierta para cargarlos después.
     */
    @Query("SELECT DISTINCT s FROM Sale s LEFT JOIN FETCH s.ticketIds WHERE s.status = 'COMPLETED' "
            + "AND s.id IN (SELECT v.id FROM Sale v JOIN v.ticketIds t WHERE t IN :ids)")
    List<Sale> findCompletadasConBoletos(@Param("ids") Collection<Integer> ids);
}
