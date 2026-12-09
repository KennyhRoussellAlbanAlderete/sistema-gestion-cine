package com.cinema.audit.model;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * Registro genérico de auditoría. Cada microservicio del
 * sistema publica un evento Kafka al topic "auditoria-eventos"
 * cada vez que crea, actualiza o elimina una entidad relevante.
 * Este servicio consume esos eventos y los persiste aquí,
 * formando un historial de cambios centralizado e inmutable.
 */
@Data
@Entity
@Table(name = "audit_logs")
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Microservicio de origen del evento (ej. "sale-service")
    @Column(nullable = false)
    private String service;

    // Tipo de entidad afectada (ej. "Sale", "Ticket", "User")
    @Column(nullable = false)
    private String entity;

    // ID de la entidad afectada dentro de su propio servicio
    @Column(nullable = false)
    private String entityId;

    // CREATE, UPDATE o DELETE
    @Column(nullable = false)
    private String action;

    // Usuario que realizó la acción (si se conoce)
    @Column
    private String performedBy;

    // Detalle adicional en texto libre (ej. valores anteriores,
    // razón del cambio, estado nuevo)
    @Column(length = 1000)
    private String details;

    // Momento en que ocurrió la acción en el servicio de origen
    @Column(nullable = false)
    private LocalDateTime occurredAt;

    // Momento en que este servicio recibió y persistió el evento
    @Column(nullable = false)
    private LocalDateTime recordedAt;

    @PrePersist
    public void prePersist() {
        this.recordedAt = LocalDateTime.now();
        if (this.occurredAt == null) {
            this.occurredAt = LocalDateTime.now();
        }
    }
}
