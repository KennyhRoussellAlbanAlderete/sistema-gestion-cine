package com.cinema.sale.kafka;

import com.cinema.sale.service.SaleService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Escucha las cancelaciones de funciones que publica showing-service y anula sus ventas.
 * Si algo falla, la excepción hace que Kafka reintente el mensaje (la anulación es idempotente).
 */
@Component
public class FuncionCanceladaListener {

    private static final Logger log = LoggerFactory.getLogger(FuncionCanceladaListener.class);

    private final SaleService ventas;
    private final ObjectMapper json;

    public FuncionCanceladaListener(SaleService ventas, ObjectMapper json) {
        this.ventas = ventas;
        this.json = json;
    }

    @KafkaListener(topics = "funcion-cancelada", groupId = "sale-service")
    public void alCancelarFuncion(String mensaje) throws Exception {
        JsonNode evento = json.readTree(mensaje);
        int showingId = evento.path("showingId").asInt();
        int anuladas = ventas.anularPorFuncionCancelada(showingId);
        log.info("Función {} ({} {}) cancelada: {} venta(s) anulada(s)", showingId,
                evento.path("movieTitle").asText(), evento.path("showDate").asText(), anuladas);
    }
}
