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
    private static final String TOPIC_ANULADA = "venta-anulada";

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

    /**
     * Avisa a payment-service que una venta pagada en línea se anuló, para que devuelva el dinero.
     * Es síncrono a propósito: si Kafka no confirma, la anulación falla y se puede reintentar,
     * en vez de quedar una venta anulada sin devolución.
     */
    public void publicarVentaAnulada(Integer saleId, Integer pagoId, String motivo) {
        try {
            String mensaje = objectMapper.writeValueAsString(Map.of(
                    "saleId", saleId, "pagoId", pagoId, "motivo", motivo));
            kafkaTemplate.send(TOPIC_ANULADA, String.valueOf(pagoId), mensaje).get(5, java.util.concurrent.TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo registrar la devolución del pago " + pagoId
                    + "; intente anular de nuevo", e);
        }
    }
}
