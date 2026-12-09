package com.cinema.sale.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
public class SaleEventProducer {

    private static final String TOPIC = "venta-completada";

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    // Publica los IDs de tickets de la venta para que ticket-service los marque como USED
    public void publicarVentaCompletada(Integer saleId, List<Integer> ticketIds) {
        try {
            Map<String, Object> evento = Map.of(
                    "saleId", saleId,
                    "ticketIds", ticketIds
            );
            String mensaje = objectMapper.writeValueAsString(evento);
            kafkaTemplate.send(TOPIC, mensaje);
            System.out.println("✅ Kafka - Evento publicado en [" + TOPIC + "]: " + mensaje);
        } catch (Exception e) {
            System.err.println("❌ Kafka - Error al publicar evento: " + e.getMessage());
        }
    }
}
