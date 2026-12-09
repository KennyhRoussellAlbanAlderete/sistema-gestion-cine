package com.cinema.snack.repository;

import com.cinema.snack.model.SnackOrder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface SnackOrderRepository extends JpaRepository<SnackOrder, Integer> {

    List<SnackOrder> findByUserId(Integer userId);

    List<SnackOrder> findByStatus(String status);

    List<SnackOrder> findByStatusAndCreatedAtBefore(String status, LocalDateTime limite);
}
