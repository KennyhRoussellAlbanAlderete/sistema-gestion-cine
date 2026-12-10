package com.cinema.ticket.service;

import com.cinema.common.security.Roles;
import com.cinema.common.security.SecurityUtils;
import com.cinema.common.security.UsuarioToken;
import com.cinema.common.web.Errores;
import com.cinema.ticket.client.ShowingClient;
import com.cinema.ticket.kafka.AuditEventPublisher;
import com.cinema.ticket.model.Ticket;
import com.cinema.ticket.repository.TicketRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Ciclo de vida del boleto: RESERVED (asiento apartado, sin pagar) → ACTIVE (pagado,
 * lo activa sale-service) → USED (lo marca access-service en la puerta). Un boleto
 * RESERVED que no se paga a tiempo se cancela solo y libera el asiento.
 */
@Service
public class TicketService {

    public static final String RESERVED = "RESERVED";
    public static final String ACTIVE = "ACTIVE";
    public static final String USED = "USED";
    public static final String CANCELLED = "CANCELLED";

    private static final Pattern FORMATO_ASIENTO = Pattern.compile("^[A-Z][1-9][0-9]?$");
    private static final Logger log = LoggerFactory.getLogger(TicketService.class);

    private final TicketRepository ticketRepository;
    private final ShowingClient showingClient;
    private final AuditEventPublisher auditEventPublisher;

    public TicketService(TicketRepository ticketRepository, ShowingClient showingClient,
                         AuditEventPublisher auditEventPublisher) {
        this.ticketRepository = ticketRepository;
        this.showingClient = showingClient;
        this.auditEventPublisher = auditEventPublisher;
    }

    public List<Ticket> getAllTickets() {
        return ticketRepository.findAll();
    }

    public Ticket getTicketById(Integer id) {
        Ticket ticket = buscar(id);
        SecurityUtils.verificarPropietario(ticket.getUserId(), Roles.DOORMAN);
        return ticket;
    }

    public List<Ticket> getTicketsByUser(Integer userId) {
        SecurityUtils.verificarPropietario(userId);
        return ticketRepository.findByUserId(userId);
    }

    public List<Ticket> getTicketsByShowing(Integer showingId) {
        return ticketRepository.findByShowingId(showingId);
    }

    /** Solo los códigos de asiento ocupados: es lo único que necesita el mapa de asientos público. */
    public List<String> getAsientosOcupados(Integer showingId) {
        return ticketRepository.asientosOcupados(showingId);
    }

    /**
     * Aparta un asiento. Un cliente solo puede comprar para sí mismo (la identidad sale del
     * token); el personal de boletería indica para qué cliente vende.
     */
    public Ticket createTicket(Integer showingId, Integer userIdSolicitado, String usernameSolicitado, String seat) {
        UsuarioToken actual = SecurityUtils.usuarioActual();
        Integer userId;
        String username;
        if (SecurityUtils.esPersonal()) {
            if (userIdSolicitado == null || usernameSolicitado == null || usernameSolicitado.isBlank()) {
                throw new Errores.ReglaNegocio("Indique el cliente para el que se vende el boleto");
            }
            userId = userIdSolicitado;
            username = usernameSolicitado;
        } else {
            if (actual.id() == null) {
                throw new Errores.ReglaNegocio("Sesión desactualizada: vuelva a iniciar sesión");
            }
            userId = actual.id();
            username = actual.username();
        }

        String asiento = seat == null ? "" : seat.trim().toUpperCase(Locale.ROOT);
        if (!FORMATO_ASIENTO.matcher(asiento).matches()) {
            throw new Errores.ReglaNegocio("Asiento no válido: " + seat);
        }
        if (showingId == null) {
            throw new Errores.ReglaNegocio("La función es obligatoria");
        }
        if (ticketRepository.existsByShowingIdAndSeatLock(showingId, asiento)) {
            throw new Errores.Conflicto("El asiento " + asiento + " ya está ocupado");
        }

        // showing-service descuenta el asiento de forma atómica y valida que la función esté vigente.
        Map<String, Object> showing = showingClient.reserveSeat(showingId);

        Ticket ticket = new Ticket();
        ticket.setShowingId(showingId);
        ticket.setMovieTitle((String) showing.get("movieTitle"));
        ticket.setRoom((String) showing.get("room"));
        ticket.setShowDate(String.valueOf(showing.get("showDate")));
        ticket.setShowTime(String.valueOf(showing.get("showTime")));
        ticket.setUserId(userId);
        ticket.setUsername(username);
        ticket.setSeat(asiento);
        ticket.setSeatLock(asiento);
        ticket.setPrice(new BigDecimal(String.valueOf(showing.get("price"))));
        ticket.setStatus(RESERVED);

        Ticket saved;
        try {
            // El índice único (función, asiento) resuelve el caso de dos compras simultáneas.
            saved = ticketRepository.saveAndFlush(ticket);
        } catch (DataIntegrityViolationException e) {
            liberarAsiento(showingId);
            throw new Errores.Conflicto("El asiento " + asiento + " ya está ocupado");
        } catch (RuntimeException e) {
            liberarAsiento(showingId); // compensación: no dejar el asiento descontado sin boleto
            throw e;
        }

        auditEventPublisher.publicar("Ticket", String.valueOf(saved.getId()), "CREATE", actual.username(),
                "Asiento reservado: " + saved.getMovieTitle() + " - asiento " + saved.getSeat()
                        + " para " + username);
        return saved;
    }

    /** RESERVED → ACTIVE. Lo invoca sale-service cuando la venta se registra. */
    public Ticket activate(Integer id) {
        Ticket ticket = buscar(id);
        if (ACTIVE.equals(ticket.getStatus())) {
            return ticket;
        }
        if (!RESERVED.equals(ticket.getStatus())) {
            throw new Errores.Conflicto("El boleto " + id + " no está pendiente de pago (estado " + ticket.getStatus() + ")");
        }
        ticket.setStatus(ACTIVE);
        return ticketRepository.save(ticket);
    }

    public Ticket cancelTicket(Integer id) {
        return cancelTicket(id, null);
    }

    /** El motivo solo lo fija otro microservicio (por ejemplo, al cancelarse la función). */
    public Ticket cancelTicket(Integer id, String motivo) {
        Ticket ticket = buscar(id);
        SecurityUtils.verificarPropietario(ticket.getUserId());

        if (CANCELLED.equals(ticket.getStatus())) {
            throw new Errores.Conflicto("El boleto ya está cancelado");
        }
        if (USED.equals(ticket.getStatus())) {
            throw new Errores.Conflicto("No se puede cancelar un boleto ya utilizado");
        }
        // Un boleto pagado forma parte de una venta: se anula anulando la venta (sale-service),
        // para que el total cobrado y los boletos nunca queden desalineados.
        if (ACTIVE.equals(ticket.getStatus()) && !SecurityUtils.esInterno()) {
            throw new Errores.Conflicto(SecurityUtils.esPersonal()
                    ? "El boleto está pagado: anula la venta desde Ventas"
                    : "Los boletos pagados solo se anulan en boletería");
        }

        if (motivo != null && !motivo.isBlank() && SecurityUtils.esInterno()) {
            ticket.setMotivoCancelacion(motivo.length() > 120 ? motivo.substring(0, 120) : motivo);
        }
        Ticket saved = cancelar(ticket);
        auditEventPublisher.publicar("Ticket", String.valueOf(saved.getId()), "UPDATE",
                SecurityUtils.nombreActual(), "Boleto cancelado: asiento " + saved.getSeat()
                        + (saved.getMotivoCancelacion() != null ? " (" + saved.getMotivoCancelacion() + ")" : ""));
        return saved;
    }

    /** ACTIVE → USED. Lo invoca access-service cuando el portero concede el acceso. */
    public Ticket markAsUsed(Integer id) {
        Ticket ticket = buscar(id);
        if (!ACTIVE.equals(ticket.getStatus())) {
            throw new Errores.Conflicto("El boleto no está activo (estado " + ticket.getStatus() + ")");
        }
        ticket.setStatus(USED);
        return ticketRepository.save(ticket);
    }

    /** Solo se eliminan boletos cancelados: uno vigente o usado pertenece a una venta o al historial de accesos. */
    public void deleteTicket(Integer id) {
        Ticket ticket = buscar(id);
        if (!CANCELLED.equals(ticket.getStatus())) {
            throw new Errores.Conflicto("Solo se pueden eliminar boletos cancelados");
        }
        ticketRepository.delete(ticket);
        auditEventPublisher.publicar("Ticket", String.valueOf(id), "DELETE", SecurityUtils.nombreActual(),
                "Boleto eliminado: asiento " + ticket.getSeat());
    }

    /** Cancela las reservas que no se pagaron dentro del plazo y libera sus asientos. */
    public int expirarReservasVencidas(int minutos) {
        List<Ticket> vencidas = ticketRepository.findByStatusAndCreatedAtBefore(RESERVED,
                LocalDateTime.now().minusMinutes(minutos));
        for (Ticket t : vencidas) {
            cancelar(t);
            auditEventPublisher.publicar("Ticket", String.valueOf(t.getId()), "UPDATE", "sistema",
                    "Reserva vencida sin pago: asiento " + t.getSeat() + " liberado");
        }
        return vencidas.size();
    }

    private Ticket cancelar(Ticket ticket) {
        ticket.setStatus(CANCELLED);
        ticket.setSeatLock(null);
        Ticket saved = ticketRepository.save(ticket);
        liberarAsiento(ticket.getShowingId());
        return saved;
    }

    private void liberarAsiento(Integer showingId) {
        try {
            showingClient.releaseSeat(showingId);
        } catch (RuntimeException e) {
            log.error("No se pudo liberar un asiento de la función {}", showingId, e);
        }
    }

    private Ticket buscar(Integer id) {
        return ticketRepository.findById(id)
                .orElseThrow(() -> new Errores.NoEncontrado("Boleto no encontrado con ID: " + id));
    }
}
