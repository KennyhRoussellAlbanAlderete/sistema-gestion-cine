package com.cinema.snack.repository;

import com.cinema.snack.model.SnackProduct;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SnackProductRepository extends JpaRepository<SnackProduct, Integer> {

    List<SnackProduct> findByStatus(String status);

    List<SnackProduct> findByCategory(String category);

    List<SnackProduct> findByStatusAndCategory(String status, String category);

    /**
     * Descuenta stock solo si alcanza, en una única sentencia: dos pedidos simultáneos
     * no pueden vender más unidades de las que hay.
     *
     * @return 1 si se descontó, 0 si no había stock suficiente
     */
    @Modifying(clearAutomatically = true)
    @Query("update SnackProduct p set p.stock = p.stock - :cantidad where p.id = :id and p.stock >= :cantidad")
    int descontarStock(@Param("id") Integer id, @Param("cantidad") int cantidad);

    @Modifying(clearAutomatically = true)
    @Query("update SnackProduct p set p.stock = p.stock + :cantidad where p.id = :id")
    int devolverStock(@Param("id") Integer id, @Param("cantidad") int cantidad);
}
