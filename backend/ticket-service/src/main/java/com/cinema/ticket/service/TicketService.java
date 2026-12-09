package com.cinema.ticket.service;

import com.cinema.ticket.client.ShowingClient;
import com.cinema.ticket.kafka.AuditEventPublisher;
import com.cinema.ticket.model.Ticket;
import com.cinema.ticket.repository.TicketRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Service
public class TicketService {

    @Autowired
    private TicketRepository ticketRepository;

    @Autowired
    private ShowingClient showingClient;  // ✅ Feign en lugar de RestTemplate

    @Autowired
    private AuditEventPublisher auditEventPublisher;

    public List<Ticket> getAllTickets() {
        return ticketRepository.findAll();
    }

    public Ticket getTicketById(Integer id) {
        return ticketRepository.findById(id)
                .orElseThrow(() -> new RuntimeException(
                        "Ticket no encontrado con ID: " + id));
    }

    public List<Ticket> getTicketsByUser(Integer userId) {
        return ticketRepository.findByUserId(userId);
    }

    public List<Ticket> getTicketsByShowing(Integer showingId) {
        return ticketRepository.findByShowingId(showingId);
    }

    public Ticket createTicket(Integer showingId, Integer userId,
                               String username, String seat) {

        // Verificar que el asiento no esté tomado
        if (ticketRepository.existsByShowingIdAndSeat(showingId, seat)) {
            throw new RuntimeException("El asiento " + seat + " ya está ocupado");
        }

        // ✅ Feign llama al showing-service y reserva el asiento
        Map<String, Object> showing = showingClient.reserveSeat(showingId);

        if (showing == null) {
            throw new RuntimeException(
                    "No se pudo conectar con el servicio de funciones");
        }

        Ticket ticket = new Ticket();
        ticket.setShowingId(showingId);
        ticket.setMovieTitle((String) showing.get("movieTitle"));
        ticket.setRoom((String) showing.get("room"));
        ticket.setShowDate(showing.get("showDate").toString());
        ticket.setShowTime(showing.get("showTime").toString());
        ticket.setUserId(userId);
        ticket.setUsername(username);
        ticket.setSeat(seat);
        ticket.setPrice(new BigDecimal(showing.get("price").toString()));
        ticket.setStatus("ACTIVE");

        Ticket saved = ticketRepository.save(ticket);

        auditEventPublisher.publicar("Ticket", String.valueOf(saved.getId()),
                "CREATE", username,
                "Boleto comprado: " + saved.getMovieTitle()
                        + " - asiento " + saved.getSeat());

        return saved;
    }

    public Ticket cancelTicket(Integer id) {
        Ticket ticket = getTicketById(id);

        if ("CANCELLED".equals(ticket.getStatus())) {
            throw new RuntimeException("El ticket ya está cancelado");
        }
        if ("USED".equals(ticket.getStatus())) {
            throw new RuntimeException(
                    "No se puede cancelar un ticket ya utilizado");
        }

        // ✅ Feign libera el asiento en showing-service
        showingClient.releaseSeat(ticket.getShowingId());

        ticket.setStatus("CANCELLED");
        Ticket saved = ticketRepository.save(ticket);

        auditEventPublisher.publicar("Ticket", String.valueOf(saved.getId()),
                "UPDATE", ticket.getUsername(),
                "Boleto cancelado: asiento " + saved.getSeat());

        return saved;
    }

    public Ticket markAsUsed(Integer id) {
        Ticket ticket = getTicketById(id);
        if (!"ACTIVE".equals(ticket.getStatus())) {
            throw new RuntimeException("El ticket no está activo");
        }
        ticket.setStatus("USED");
        return ticketRepository.save(ticket);
    }

    public void deleteTicket(Integer id) {
        Ticket ticket = getTicketById(id);
        ticketRepository.delete(ticket);
        auditEventPublisher.publicar("Ticket", String.valueOf(id),
                "DELETE", ticket.getUsername(),
                "Boleto eliminado: asiento " + ticket.getSeat());
    }
}
