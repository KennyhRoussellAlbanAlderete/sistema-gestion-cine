package com.cinema.ticket.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

// name debe coincidir exactamente con spring.application.name del showing-service
@FeignClient(name = "showing-service")
public interface ShowingClient {

    // Obtener datos de una función
    @GetMapping("/api/showings/{id}")
    Map<String, Object> getShowing(@PathVariable("id") Integer id);

    // Reservar asiento (descuenta availableSeats en 1)
    @PutMapping("/api/showings/{id}/reserve-seat")
    Map<String, Object> reserveSeat(@PathVariable("id") Integer id);

    // Liberar asiento (suma availableSeats en 1)
    @PutMapping("/api/showings/{id}/release-seat")
    Map<String, Object> releaseSeat(@PathVariable("id") Integer id);
}
