package com.cinema.access.service;

import com.cinema.access.client.TicketClient;
import com.cinema.access.dto.AccessRequestDTO;
import com.cinema.access.dto.AccessResponseDTO;
import com.cinema.access.kafka.AuditEventPublisher;
import com.cinema.access.repository.AccessLogRepository;
import com.cinema.common.security.SesionDePrueba;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccessLogServiceTest {

    @Mock AccessLogRepository repo;
    @Mock TicketClient tickets;
    @Mock AuditEventPublisher audit;
    @InjectMocks AccessLogService service;

    @BeforeEach
    void setUp() {
        SesionDePrueba.como(4, "portero1", "DOORMAN");
        when(repo.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    @AfterEach
    void tearDown() {
        SesionDePrueba.limpiar();
    }

    private AccessResponseDTO validar(String estado, LocalDate fecha) {
        when(tickets.getTicket(1)).thenReturn(Map.of("status", estado, "showDate", fecha.toString(),
                "movieTitle", "Dune", "room", "Sala 1", "seat", "B5", "username", "cliente1"));
        AccessRequestDTO req = new AccessRequestDTO();
        req.setTicketId(1);
        req.setValidatedBy("alguien-mas");
        return service.validateAccess(req);
    }

    @Test
    void boletoPagadoDeHoyConcedeAccesoYSeMarcaUsado() {
        AccessResponseDTO r = validar("ACTIVE", LocalDate.now());

        assertEquals("GRANTED", r.getStatus());
        assertEquals("portero1", r.getValidatedBy()); // del token, no del body
        verify(tickets).markAsUsed(1);
    }

    @Test
    void boletoDeOtraFechaEsDenegado() {
        AccessResponseDTO r = validar("ACTIVE", LocalDate.now().plusDays(1));

        assertEquals("DENIED", r.getStatus());
        verify(tickets, never()).markAsUsed(anyInt());
    }

    @Test
    void boletoSinPagarEsDenegado() {
        AccessResponseDTO r = validar("RESERVED", LocalDate.now());

        assertEquals("DENIED", r.getStatus());
        assertEquals("El boleto no ha sido pagado", r.getDenialReason());
    }
}
