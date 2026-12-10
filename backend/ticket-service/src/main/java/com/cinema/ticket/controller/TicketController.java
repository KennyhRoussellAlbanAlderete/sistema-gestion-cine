package com.cinema.ticket.controller;

import com.cinema.ticket.model.Ticket;
import com.cinema.ticket.service.TicketService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/tickets")
public class TicketController {

    private final TicketService ticketService;

    public TicketController(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    @GetMapping
    public List<Ticket> getAllTickets() {
        return ticketService.getAllTickets();
    }

    @GetMapping("/{id}")
    public Ticket getTicketById(@PathVariable Integer id) {
        return ticketService.getTicketById(id);
    }

    @GetMapping("/user/{userId}")
    public List<Ticket> getTicketsByUser(@PathVariable Integer userId) {
        return ticketService.getTicketsByUser(userId);
    }

    /** Uso interno de boletería y administración (incluye datos del cliente). */
    @GetMapping("/showing/{showingId}")
    public List<Ticket> getTicketsByShowing(@PathVariable Integer showingId) {
        return ticketService.getTicketsByShowing(showingId);
    }

    /** Público: asientos ocupados de una función, sin datos personales. */
    @GetMapping("/showing/{showingId}/seats")
    public List<String> getOccupiedSeats(@PathVariable Integer showingId) {
        return ticketService.getAsientosOcupados(showingId);
    }

    /** Aparta el asiento (estado RESERVED) hasta que se registre la venta. */
    @PostMapping
    public Ticket createTicket(@Valid @RequestBody CreateTicketRequest req) {
        return ticketService.createTicket(req.getShowingId(), req.getUserId(), req.getUsername(), req.getSeat());
    }

    @PutMapping("/{id}/activate")
    public Ticket activate(@PathVariable Integer id) {
        return ticketService.activate(id);
    }

    @PutMapping("/{id}/cancel")
    public Ticket cancelTicket(@PathVariable Integer id,
                               @RequestParam(value = "motivo", required = false) String motivo) {
        return ticketService.cancelTicket(id, motivo);
    }

    @PutMapping("/{id}/use")
    public Ticket markAsUsed(@PathVariable Integer id) {
        return ticketService.markAsUsed(id);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<String> deleteTicket(@PathVariable Integer id) {
        ticketService.deleteTicket(id);
        return ResponseEntity.ok("Ticket eliminado correctamente");
    }

    /** userId y username solo se usan cuando vende el personal; para clientes salen del token. */
    @Data
    static class CreateTicketRequest {
        @NotNull private Integer showingId;
        private Integer userId;
        private String username;
        @NotBlank private String seat;
    }
}
