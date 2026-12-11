package com.cinema.payment.controller;

import com.cinema.payment.model.Pago;
import com.cinema.payment.service.PagoService;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/payments")
public class PagoController {

    private final PagoService pagos;

    public PagoController(PagoService pagos) {
        this.pagos = pagos;
    }

    /** Pasarela activa, para que la web sepa qué pantalla de pago mostrar. */
    @GetMapping("/proveedor")
    public Map<String, String> proveedor() {
        return Map.of("proveedor", pagos.proveedor());
    }

    /** El cliente abre el pago de sus reservas. El monto lo calcula el servidor. */
    @PostMapping
    public Pago iniciar(@RequestBody IniciarPago req) {
        return pagos.iniciar(req.ticketIds(), req.snackOrderId());
    }

    /** Estado del pago. paymentId llega cuando Mercado Pago devuelve al cliente a la web. */
    @GetMapping("/{id}")
    public Pago consultar(@PathVariable Integer id, @RequestParam(value = "paymentId", required = false) String paymentId) {
        return pagos.consultar(id, paymentId);
    }

    @PostMapping("/{id}/simulador")
    public Pago pagarConPasarelaDePrueba(@PathVariable Integer id, @RequestBody TarjetaDePrueba t) {
        return pagos.pagarConPasarelaDePrueba(id, t.titular(), t.ultimos4(), t.marca());
    }

    @PutMapping("/{id}/cancel")
    public Pago cancelar(@PathVariable Integer id) {
        return pagos.cancelar(id);
    }

    @GetMapping
    public List<Pago> listar() {
        return pagos.listar();
    }

    @PostMapping("/{id}/reintentar")
    public Pago reintentar(@PathVariable Integer id) {
        return pagos.reintentar(id);
    }

    /**
     * Notificaciones de Mercado Pago (público). Los datos de la notificación solo dicen qué pago
     * mirar; el estado se consulta a la API. Responde 200 para que Mercado Pago no reintente.
     */
    @PostMapping("/webhooks/mercadopago")
    public ResponseEntity<Void> webhookMercadoPago(
            @RequestParam(value = "type", required = false) String type,
            @RequestParam(value = "topic", required = false) String topic,
            @RequestParam(value = "data.id", required = false) String dataId,
            @RequestParam(value = "id", required = false) String id,
            @RequestHeader(value = "x-signature", required = false) String firma,
            @RequestHeader(value = "x-request-id", required = false) String requestId,
            @RequestBody(required = false) JsonNode cuerpo) {
        String tipo = type != null ? type : topic != null ? topic : cuerpo == null ? null : cuerpo.path("type").asText(null);
        String recurso = dataId != null ? dataId
                : cuerpo != null && cuerpo.path("data").hasNonNull("id") ? cuerpo.path("data").path("id").asText() : id;
        boolean valida = pagos.notificacionMercadoPago(tipo, recurso, firma, requestId);
        return valida ? ResponseEntity.ok().build() : ResponseEntity.status(401).build();
    }

    public record IniciarPago(List<Integer> ticketIds, Integer snackOrderId) {
    }

    /** Solo titular y últimos 4 dígitos: el número completo de la tarjeta no sale del navegador. */
    public record TarjetaDePrueba(String titular, String ultimos4, String marca) {
    }
}
