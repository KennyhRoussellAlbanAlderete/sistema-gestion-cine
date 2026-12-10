package com.cinema.sale.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Map;

/** El token del usuario y la clave interna se agregan con el interceptor de cinema-common. */
@FeignClient(name = "ticket-service")
public interface TicketClient {

    @GetMapping("/api/tickets/{id}")
    Map<String, Object> getTicket(@PathVariable("id") Integer id);

    @PutMapping("/api/tickets/{id}/activate")
    Map<String, Object> activate(@PathVariable("id") Integer id);

    @PutMapping("/api/tickets/{id}/cancel")
    Map<String, Object> cancel(@PathVariable("id") Integer id);

    @PutMapping("/api/tickets/{id}/cancel")
    Map<String, Object> cancelarConMotivo(@PathVariable("id") Integer id, @RequestParam("motivo") String motivo);

    @GetMapping("/api/tickets/showing/{showingId}")
    List<Map<String, Object>> getByShowing(@PathVariable("showingId") Integer showingId);
}
