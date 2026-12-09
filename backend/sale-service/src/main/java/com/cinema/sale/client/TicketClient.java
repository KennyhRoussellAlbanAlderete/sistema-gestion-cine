package com.cinema.sale.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.Map;

@FeignClient(name = "ticket-service")
public interface TicketClient {

    @GetMapping("/api/tickets/{id}")
    Map<String, Object> getTicket(@PathVariable("id") Integer id);
}
