package com.cinema.ticket.controller;

import com.cinema.ticket.model.Ticket;
import com.cinema.ticket.service.TicketService;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/tickets")
@CrossOrigin(origins = "*")
public class TicketController {

    @Autowired
    private TicketService ticketService;

    // GET - Todos los tickets
    @GetMapping
    public ResponseEntity<List<Ticket>> getAllTickets() {
        return ResponseEntity.ok(ticketService.getAllTickets());
    }

    // GET - Ticket por ID
    @GetMapping("/{id}")
    public ResponseEntity<Ticket> getTicketById(@PathVariable Integer id) {
        return ResponseEntity.ok(ticketService.getTicketById(id));
    }

    // GET - Tickets por usuario
    @GetMapping("/user/{userId}")
    public ResponseEntity<List<Ticket>> getTicketsByUser(@PathVariable Integer userId) {
        return ResponseEntity.ok(ticketService.getTicketsByUser(userId));
    }

    // GET - Tickets por función
    @GetMapping("/showing/{showingId}")
    public ResponseEntity<List<Ticket>> getTicketsByShowing(
            @PathVariable Integer showingId) {
        return ResponseEntity.ok(ticketService.getTicketsByShowing(showingId));
    }

    // POST - Crear ticket (reserva asiento en showing-service)
    @PostMapping
    public ResponseEntity<Ticket> createTicket(@RequestBody CreateTicketRequest req) {
        return ResponseEntity.ok(ticketService.createTicket(
                req.getShowingId(),
                req.getUserId(),
                req.getUsername(),
                req.getSeat()
        ));
    }

    // PUT - Cancelar ticket (libera asiento en showing-service)
    @PutMapping("/{id}/cancel")
    public ResponseEntity<Ticket> cancelTicket(@PathVariable Integer id) {
        return ResponseEntity.ok(ticketService.cancelTicket(id));
    }

    // PUT - Marcar como usado (portero valida entrada)
    @PutMapping("/{id}/use")
    public ResponseEntity<Ticket> markAsUsed(@PathVariable Integer id) {
        return ResponseEntity.ok(ticketService.markAsUsed(id));
    }

    // DELETE - Eliminar ticket
    @DeleteMapping("/{id}")
    public ResponseEntity<String> deleteTicket(@PathVariable Integer id) {
        ticketService.deleteTicket(id);
        return ResponseEntity.ok("Ticket eliminado correctamente");
    }

    // ─── DTO interno ─────────────────────────────────────────
    @Data
    static class CreateTicketRequest {
        @NotNull private Integer showingId;
        @NotNull private Integer userId;
        @NotBlank private String username;
        @NotBlank private String seat;
    }
}
