package com.cinema.ticket.service;

import com.cinema.common.security.SesionDePrueba;
import com.cinema.common.web.Errores;
import com.cinema.ticket.client.ShowingClient;
import com.cinema.ticket.kafka.AuditEventPublisher;
import com.cinema.ticket.model.Ticket;
import com.cinema.ticket.repository.TicketRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TicketServiceTest {

    @Mock TicketRepository repo;
    @Mock ShowingClient showingClient;
    @Mock AuditEventPublisher audit;
    TicketService service;

    @BeforeEach
    void setUp() {
        service = new TicketService(repo, showingClient, audit);
        SesionDePrueba.como(7, "cliente1", "CLIENT");
    }

    @AfterEach
    void tearDown() {
        SesionDePrueba.limpiar();
    }

    private static Map<String, Object> funcion() {
        return Map.of("movieTitle", "Dune", "room", "Sala 1", "showDate", "2030-01-10",
                "showTime", "19:30:00", "price", 18.5);
    }

    private static Ticket boleto(String estado, int userId) {
        Ticket t = new Ticket();
        t.setId(1);
        t.setShowingId(3);
        t.setUserId(userId);
        t.setSeat("B5");
        t.setSeatLock("CANCELLED".equals(estado) ? null : "B5");
        t.setStatus(estado);
        t.setPrice(BigDecimal.TEN);
        return t;
    }

    @Test
    void clienteCompraParaSiMismoAunqueEnvieOtroUsuario() {
        when(repo.existsByShowingIdAndSeatLock(3, "B5")).thenReturn(false);
        when(showingClient.reserveSeat(3)).thenReturn(funcion());
        when(repo.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));

        Ticket t = service.createTicket(3, 99, "otro-usuario", " b5 ");

        assertEquals(7, t.getUserId());
        assertEquals("cliente1", t.getUsername());
        assertEquals("B5", t.getSeat());
        assertEquals("B5", t.getSeatLock());
        assertEquals("RESERVED", t.getStatus());
        assertEquals(new BigDecimal("18.5"), t.getPrice());
    }

    @Test
    void cajeroVendeParaElClienteIndicado() {
        SesionDePrueba.como(2, "cajero1", "CASHIER");
        when(showingClient.reserveSeat(3)).thenReturn(funcion());
        when(repo.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));

        Ticket t = service.createTicket(3, 15, "cliente9", "A1");

        assertEquals(15, t.getUserId());
        assertEquals("cliente9", t.getUsername());
    }

    @Test
    void asientoOcupadoNoDescuentaAsientos() {
        when(repo.existsByShowingIdAndSeatLock(3, "B5")).thenReturn(true);

        assertThrows(Errores.Conflicto.class, () -> service.createTicket(3, null, null, "B5"));
        verify(showingClient, never()).reserveSeat(anyInt());
    }

    @Test
    void compraSimultaneaDelMismoAsientoLiberaElDescuento() {
        when(showingClient.reserveSeat(3)).thenReturn(funcion());
        when(repo.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("uk_ticket_funcion_asiento"));

        assertThrows(Errores.Conflicto.class, () -> service.createTicket(3, null, null, "B5"));
        verify(showingClient).releaseSeat(3);
    }

    @Test
    void rechazaAsientosConFormatoInvalido() {
        assertThrows(Errores.ReglaNegocio.class, () -> service.createTicket(3, null, null, "Z0"));
        assertThrows(Errores.ReglaNegocio.class, () -> service.createTicket(3, null, null, "B5; DROP"));
    }

    @Test
    void cancelarLiberaElAsientoParaRevenderlo() {
        Ticket t = boleto("RESERVED", 7);
        when(repo.findById(1)).thenReturn(Optional.of(t));
        when(repo.save(any())).thenAnswer(i -> i.getArgument(0));

        Ticket cancelado = service.cancelTicket(1);

        assertEquals("CANCELLED", cancelado.getStatus());
        assertNull(cancelado.getSeatLock());
        verify(showingClient).releaseSeat(3);
    }

    @Test
    void clienteNoPuedeAnularUnBoletoPagado() {
        when(repo.findById(1)).thenReturn(Optional.of(boleto("ACTIVE", 7)));
        assertThrows(Errores.Conflicto.class, () -> service.cancelTicket(1));
    }

    @Test
    void cajeroTampocoAnulaUnBoletoPagadoFueraDeSuVenta() {
        SesionDePrueba.como(2, "cajero1", "CASHIER");
        when(repo.findById(1)).thenReturn(Optional.of(boleto("ACTIVE", 7)));
        assertThrows(Errores.Conflicto.class, () -> service.cancelTicket(1));
    }

    @Test
    void laAnulacionDeUnaVentaSiCancelaSusBoletosPagados() {
        SesionDePrueba.como(2, "cajero1", "CASHIER", true);
        when(repo.findById(1)).thenReturn(Optional.of(boleto("ACTIVE", 7)));
        when(repo.save(any())).thenAnswer(i -> i.getArgument(0));
        assertEquals("CANCELLED", service.cancelTicket(1).getStatus());
    }

    @Test
    void clienteNoPuedeCancelarBoletosAjenos() {
        when(repo.findById(1)).thenReturn(Optional.of(boleto("RESERVED", 8)));
        assertThrows(AccessDeniedException.class, () -> service.cancelTicket(1));
    }

    @Test
    void clienteNoVeBoletosDeOtroUsuario() {
        assertThrows(AccessDeniedException.class, () -> service.getTicketsByUser(8));
        verify(repo, never()).findByUserId(anyInt());
    }

    @Test
    void soloUnBoletoReservadoSePuedeActivar() {
        when(repo.findById(1)).thenReturn(Optional.of(boleto("USED", 7)));
        assertThrows(Errores.Conflicto.class, () -> service.activate(1));

        Ticket reservado = boleto("RESERVED", 7);
        when(repo.findById(1)).thenReturn(Optional.of(reservado));
        when(repo.save(any())).thenAnswer(i -> i.getArgument(0));
        assertEquals("ACTIVE", service.activate(1).getStatus());
    }

    @Test
    void reservasVencidasSeCancelanYLiberanAsiento() {
        when(repo.findByStatusAndCreatedAtBefore(eq("RESERVED"), any()))
                .thenReturn(List.of(boleto("RESERVED", 7), boleto("RESERVED", 9)));
        when(repo.save(any())).thenAnswer(i -> i.getArgument(0));

        assertEquals(2, service.expirarReservasVencidas(15));
        verify(showingClient, times(2)).releaseSeat(3);
        verify(audit, times(2)).publicar(anyString(), anyString(), eq("UPDATE"), eq("sistema"), anyString());
    }

    @Test
    void soloSeEliminanBoletosCancelados() {
        SesionDePrueba.como(1, "admin", "ADMIN");
        when(repo.findById(1)).thenReturn(Optional.of(boleto("ACTIVE", 7)));
        assertThrows(Errores.Conflicto.class, () -> service.deleteTicket(1));
        verify(repo, never()).delete(any());
    }
}
