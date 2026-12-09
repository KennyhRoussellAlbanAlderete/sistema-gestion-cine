package com.cinema.ticket.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
public class SaleEventConsumer {

    @Autowired
    private ObjectMapper objectMapper;

    // Escucha el topic "venta-completada" publicado por sale-service.
    //
    // IMPORTANTE: este evento solo confirma que la venta se registró
    // correctamente. NO debe marcar los tickets como USED — un ticket
    // recién comprado debe permanecer ACTIVE hasta que el portero lo
    // valide físicamente en la puerta de la sala (access-service es
    // el único responsable de esa transición, vía markAsUsed()).
    //
    // Si en el futuro se requiere reaccionar a este evento (por
    // ejemplo, para auditoría), agregar la lógica aquí sin tocar
    // el status del ticket.
    @KafkaListener(topics = "venta-completada", groupId = "ticket-group")
    public void consumirVentaCompletada(String mensaje) {
        try {
            System.out.println("📨 Kafka - Evento recibido: " + mensaje);

            Map<String, Object> evento = objectMapper.readValue(mensaje, Map.class);
            Integer saleId = (Integer) evento.get("saleId");
            List<Integer> ticketIds = (List<Integer>) evento.get("ticketIds");

            System.out.println("ℹ️ Venta " + saleId + " confirmada para tickets "
                    + ticketIds + " (permanecen ACTIVE hasta validar acceso)");

        } catch (Exception e) {
            System.err.println("❌ Kafka - Error al procesar evento: " + e.getMessage());
        }
    }
}

