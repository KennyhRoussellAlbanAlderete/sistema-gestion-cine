package com.cinema.access.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;

import java.util.Map;

// name debe coincidir exactamente con spring.application.name del ticket-service
@FeignClient(name = "ticket-service", configuration = FeignConfig.class)
public interface TicketClient {

    // Obtener datos de un boleto para validar su estado
    @GetMapping("/api/tickets/{id}")
    Map<String, Object> getTicket(@PathVariable("id") Integer id);

    // Marcar boleto como USED tras acceso concedido
    @PutMapping("/api/tickets/{id}/use")
    Map<String, Object> markAsUsed(@PathVariable("id") Integer id);
}
