package com.cinema.access.model;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "access_logs")
public class AccessLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    // Referencia al ticket-service por ID (sin FK entre microservicios)
    @Column(nullable = false)
    private Integer ticketId;

    // Datos del ticket guardados localmente (desnormalización en microservicios)
    // Evita llamar a ticket-service en cada consulta de historial
    @Column
    private String movieTitle;

    @Column
    private String room;

    @Column
    private String seat;

    // Username del dueño del boleto (copiado desde ticket-service al validar)
    @Column(name = "username")
    private String username;

    // Username del validador (portero) obtenido del JWT o request
    @Column(nullable = false)
    private String validatedBy;

    @Column(nullable = false)
    private LocalDateTime validatedAt;

    // "GRANTED" o "DENIED"
    @Column(nullable = false)
    private String status;

    @Column(length = 255)
    private String denialReason;

    @PrePersist
    public void prePersist() {
        this.validatedAt = LocalDateTime.now();
    }
}
