package com.cinema.snack.model;

import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Entity
@Table(name = "snack_orders")
public class SnackOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false)
    private Integer userId;

    @Column(nullable = false)
    private String username;

    @OneToMany(mappedBy = "snackOrder", cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    private List<SnackOrderItem> items;

    @Column(nullable = false)
    private BigDecimal total;

    // PENDING, CONFIRMED, CANCELLED
    @Column(nullable = false)
    private String status = "PENDING";

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        this.createdAt = LocalDateTime.now();
    }
}
