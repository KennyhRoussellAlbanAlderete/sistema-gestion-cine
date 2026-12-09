package com.cinema.ticket.kafka;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Escucha "venta-completada". La activación de los boletos (RESERVED → ACTIVE) la hace
 * sale-service de forma síncrona para que la compra falle si no se puede activar;
 * este consumidor queda como punto de extensión (por ejemplo, enviar el boleto por correo).
 */
@Component
public class SaleEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(SaleEventConsumer.class);

    @KafkaListener(topics = "venta-completada", groupId = "ticket-group")
    public void consumirVentaCompletada(String mensaje) {
        log.info("Evento venta-completada recibido: {}", mensaje);
    }
}
