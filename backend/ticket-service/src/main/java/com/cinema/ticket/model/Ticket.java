package com.cinema.ticket.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "tickets")
public class Ticket {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    // Referencia al showing-service por ID
    @NotNull(message = "El ID de la función es obligatorio")
    @Column(nullable = false)
    private Integer showingId;

    // Datos de la función guardados localmente (no FK entre microservicios)
    @Column(nullable = false)
    private String movieTitle;

    @Column(nullable = false)
    private String room;

    @Column(nullable = false)
    private String showDate;

    @Column(nullable = false)
    private String showTime;

    // Referencia al usuario por ID
    @NotNull(message = "El ID del usuario es obligatorio")
    @Column(nullable = false)
    private Integer userId;

    @Column(nullable = false)
    private String username;

    @NotBlank(message = "El asiento es obligatorio")
    @Size(max = 10)
    @Column(nullable = false)
    private String seat;

    @Column(nullable = false)
    private BigDecimal price;

    // ACTIVE, USED, CANCELLED
    @Column(nullable = false)
    private String status = "ACTIVE";

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        this.createdAt = LocalDateTime.now();
    }
}
