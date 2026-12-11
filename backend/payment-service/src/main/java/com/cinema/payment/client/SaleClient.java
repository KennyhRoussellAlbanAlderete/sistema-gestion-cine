package com.cinema.payment.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@FeignClient(name = "sale-service")
public interface SaleClient {

    /** Emite la venta de un pago aprobado. Idempotente por pagoId. Requiere la clave interna. */
    @PostMapping("/api/sales/web")
    Map<String, Object> registrarVentaWeb(@RequestBody VentaWeb venta);

    record VentaWeb(Integer userId, String username, List<Integer> ticketIds, Integer snackOrderId,
                    Integer pagoId, BigDecimal monto, String medioPago) {
    }
}
