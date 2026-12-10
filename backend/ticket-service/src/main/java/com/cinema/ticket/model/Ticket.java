package com.cinema.ticket.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "tickets", uniqueConstraints =
        // Un asiento vigente por función. seatLock vale null en boletos cancelados, y MySQL
        // permite varios NULL en un índice único, así el asiento cancelado puede volver a venderse.
        @UniqueConstraint(name = "uk_ticket_funcion_asiento", columnNames = {"showing_id", "seat_lock"}))
public class Ticket {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    // Referencia al showing-service por ID
    @NotNull(message = "El ID de la función es obligatorio")
    @Column(name = "showing_id", nullable = false)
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

    // RESERVED (sin pagar) -> ACTIVE (pagado) -> USED; o CANCELLED
    @Column(nullable = false)
    private String status = "RESERVED";

    /** Igual a seat mientras el boleto está vigente; null cuando se cancela. */
    @com.fasterxml.jackson.annotation.JsonIgnore
    @Column(name = "seat_lock", length = 10)
    private String seatLock;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        this.createdAt = LocalDateTime.now();
    }

    /** Por qué se canceló (por ejemplo "Función cancelada"); se muestra al cliente en su historial. */
    @Column(length = 120)
    private String motivoCancelacion;
}
