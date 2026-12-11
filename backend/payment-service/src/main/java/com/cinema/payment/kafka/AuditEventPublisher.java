package com.cinema.payment.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Publica eventos de auditoría al topic compartido
 * "auditoria-eventos", consumido por audit-service.
 *
 * Se usa cada vez que este microservicio crea, actualiza o
 * elimina una entidad relevante, registrando quién hizo el
 * cambio y cuándo, para el módulo de auditoría del sistema.
 */
@Component
public class AuditEventPublisher {

    private static final String TOPIC = "auditoria-eventos";
    private static final String SERVICE_NAME = "payment-service";

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    public void publicar(String entity, String entityId, String action,
                          String performedBy, String details) {
        try {
            Map<String, Object> evento = new LinkedHashMap<>();
            evento.put("service", SERVICE_NAME);
            evento.put("entity", entity);
            evento.put("entityId", entityId);
            evento.put("action", action);
            evento.put("performedBy", performedBy);
            evento.put("details", details);
            evento.put("occurredAt", LocalDateTime.now().toString());

            String mensaje = objectMapper.writeValueAsString(evento);
            kafkaTemplate.send(TOPIC, mensaje);
        } catch (Exception e) {
            // La auditoría nunca debe interrumpir la operación principal
            System.err.println("⚠️ Auditoría - No se pudo publicar evento: "
                    + e.getMessage());
        }
    }
}
