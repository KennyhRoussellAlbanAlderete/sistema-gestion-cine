package com.cinema.audit.dto;

import lombok.Data;

/**
 * Contrato del evento de auditoría que publican los demás
 * microservicios al topic "auditoria-eventos". Todos los
 * productores deben enviar un JSON con esta misma forma.
 */
@Data
public class AuditEventDTO {
    private String service;
    private String entity;
    private String entityId;
    private String action;       // CREATE, UPDATE, DELETE
    private String performedBy;
    private String details;
    private String occurredAt;   // ISO-8601, ej. 2026-06-17T10:30:00
}
