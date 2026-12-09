package com.cinema.snack.repository;

import com.cinema.snack.model.SnackProduct;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SnackProductRepository extends JpaRepository<SnackProduct, Integer> {
    List<SnackProduct> findByStatus(String status);
    List<SnackProduct> findByCategory(String category);
    List<SnackProduct> findByStatusAndCategory(String status, String category);
}
