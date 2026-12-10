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
    List<Sale> findByCashierId(Integer cashierId);
    List<Sale> findByStatus(String status);
    List<Sale> findAllByOrderByCreatedAtDesc();

    @Query("SELECT SUM(s.total) FROM Sale s WHERE s.status = 'COMPLETED'")
    BigDecimal getTotalRevenue();

    @Query("SELECT COUNT(s) FROM Sale s WHERE s.status = 'COMPLETED'")
    Long getTotalSales();

    /** Ventas completadas que incluyen alguno de estos boletos. */
    @Query("SELECT DISTINCT s FROM Sale s JOIN s.ticketIds t WHERE t IN :ids AND s.status = 'COMPLETED'")
    List<Sale> findCompletadasConBoletos(@Param("ids") Collection<Integer> ids);
}
