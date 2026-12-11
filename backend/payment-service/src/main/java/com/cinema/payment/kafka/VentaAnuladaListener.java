package com.cinema.payment.kafka;

import com.cinema.payment.service.PagoService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * sale-service publica "venta-anulada" cuando se anula una venta pagada en línea
 * (en boletería o porque se canceló la función): aquí se devuelve el dinero.
 */
@Component
public class VentaAnuladaListener {

    private static final Logger log = LoggerFactory.getLogger(VentaAnuladaListener.class);

    private final PagoService pagos;
    private final ObjectMapper json;

    public VentaAnuladaListener(PagoService pagos, ObjectMapper json) {
        this.pagos = pagos;
        this.json = json;
    }

    @KafkaListener(topics = "venta-anulada", groupId = "payment-service")
    public void alAnularVenta(String mensaje) throws Exception {
        JsonNode e = json.readTree(mensaje);
        Integer pagoId = e.path("pagoId").isMissingNode() ? null : e.path("pagoId").asInt();
        if (pagoId == null) {
            log.warn("Aviso de venta anulada sin pago: {}", mensaje);
            return;
        }
        pagos.reembolsarPorAnulacion(pagoId, e.path("saleId").asInt(), e.path("motivo").asText("Venta anulada"));
    }
}
