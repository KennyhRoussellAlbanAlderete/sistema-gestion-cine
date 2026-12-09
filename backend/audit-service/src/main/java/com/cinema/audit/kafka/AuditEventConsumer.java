package com.cinema.audit.kafka;

import com.cinema.audit.dto.AuditEventDTO;
import com.cinema.audit.model.AuditLog;
import com.cinema.audit.repository.AuditLogRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class AuditEventConsumer {

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private ObjectMapper objectMapper;

    // Escucha el topic genérico "auditoria-eventos", publicado
    // por cualquier microservicio que registre una acción
    // auditable (CREATE, UPDATE, DELETE sobre una entidad)
    @KafkaListener(topics = "auditoria-eventos", groupId = "audit-group")
    public void consumirEventoAuditoria(String mensaje) {
        try {
            AuditEventDTO evento = objectMapper.readValue(mensaje, AuditEventDTO.class);

            AuditLog log = new AuditLog();
            log.setService(evento.getService());
            log.setEntity(evento.getEntity());
            log.setEntityId(evento.getEntityId());
            log.setAction(evento.getAction());
            log.setPerformedBy(evento.getPerformedBy());
            log.setDetails(evento.getDetails());

            if (evento.getOccurredAt() != null) {
                log.setOccurredAt(LocalDateTime.parse(evento.getOccurredAt()));
            }

            auditLogRepository.save(log);

            System.out.println("📋 Auditoría registrada: "
                    + evento.getService() + " - " + evento.getEntity()
                    + " #" + evento.getEntityId() + " - " + evento.getAction()
                    + " por " + evento.getPerformedBy());

        } catch (Exception e) {
            System.err.println("❌ Auditoría - Error al procesar evento: "
                    + e.getMessage());
        }
    }
}
