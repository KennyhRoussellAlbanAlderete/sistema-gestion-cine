package com.cinema.payment.service;

import com.cinema.common.security.SesionDePrueba;
import com.cinema.common.web.Errores;
import com.cinema.payment.client.SaleClient;
import com.cinema.payment.client.SnackClient;
import com.cinema.payment.client.TicketClient;
import com.cinema.payment.kafka.AuditEventPublisher;
import com.cinema.payment.model.Pago;
import com.cinema.payment.pasarela.PasarelaSimulada;
import com.cinema.payment.repository.PagoRepository;
import feign.FeignException;
import feign.Request;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PagoServiceTest {

    static final ZoneId LIMA = ZoneId.of("America/Lima");
    static final Clock RELOJ = Clock.fixed(Instant.parse("2026-12-10T22:00:00Z"), LIMA);

    @Mock PagoRepository pagos;
    @Mock TicketClient tickets;
    @Mock SnackClient snacks;
    @Mock SaleClient ventas;
    @Mock AuditEventPublisher auditoria;
    PasarelaSimulada pasarela = spy(new PasarelaSimulada());
    PagoService service;

    @BeforeEach
    void setUp() {
        service = new PagoService(pagos, tickets, snacks, ventas, pasarela, auditoria, RELOJ, 12);
        SesionDePrueba.como(7, "cliente1", "CLIENT");
        when(pagos.save(any())).thenAnswer(i -> {
            Pago p = i.getArgument(0);
            if (p.getId() == null) p.setId(40);
            return p;
        });
    }

    @AfterEach
    void tearDown() {
        SesionDePrueba.limpiar();
    }

    private static Map<String, Object> boleto(String estado, int userId) {
        return Map.of("status", estado, "userId", userId, "price", "18.50", "movieTitle", "Horizonte Rojo", "seat", "E5");
    }

    private Pago pendiente() {
        Pago p = new Pago();
        p.setId(40);
        p.setUserId(7);
        p.setUsername("cliente1");
        p.setTicketIds(new ArrayList<>(List.of(1)));
        p.setMonto(new BigDecimal("18.50"));
        p.setProveedor("SIMULADO");
        p.setDescripcion("1 entrada");
        p.setCreadoEn(LocalDateTime.now(RELOJ));
        p.setActualizadoEn(LocalDateTime.now(RELOJ));
        p.setVenceEn(LocalDateTime.now(RELOJ).plusMinutes(10));
        when(pagos.findById(40)).thenReturn(Optional.of(p));
        return p;
    }

    /** Simula el UPDATE atómico: el primero que llega toma el pago. */
    private void tomarFunciona(Pago p) {
        when(pagos.tomarParaEmitir(eq(40), any(), any(), any())).thenAnswer(i -> {
            if (!List.of("PENDIENTE", "CANCELADO", "EXPIRADO").contains(p.getEstado())) return 0;
            p.setEstado("PROCESANDO");
            p.setPagoExternoId(i.getArgument(1));
            return 1;
        });
    }

    private static FeignException respuesta(int status, String error) {
        Request r = Request.create(Request.HttpMethod.POST, "/api/sales/web", Map.of(), null, StandardCharsets.UTF_8, null);
        byte[] cuerpo = ("{\"status\":" + status + ",\"error\":\"" + error + "\"}").getBytes(StandardCharsets.UTF_8);
        return status == 409 ? new FeignException.Conflict(error, r, cuerpo, Map.of())
                : new FeignException.ServiceUnavailable(error, r, cuerpo, Map.of());
    }

    @Test
    void elMontoLoCalculaElServidorConBoletosYDulceria() {
        when(tickets.getTicket(1)).thenReturn(boleto("RESERVED", 7));
        when(snacks.getSnackOrder(9)).thenReturn(Map.of("status", "PENDING", "userId", 7, "total", "14.00"));

        Pago p = service.iniciar(List.of(1), 9);

        assertEquals(new BigDecimal("32.50"), p.getMonto());
        assertEquals("PENDIENTE", p.getEstado());
        assertEquals("1 entrada y dulcería", p.getDescripcion());
        assertEquals(LocalDateTime.now(RELOJ).plusMinutes(12), p.getVenceEn());
        assertEquals("CINE-40", p.getPreferenciaId());
    }

    @Test
    void noSePagaElBoletoDeOtroCliente() {
        when(tickets.getTicket(1)).thenReturn(boleto("RESERVED", 8));
        assertThrows(Errores.ReglaNegocio.class, () -> service.iniciar(List.of(1), null));
        verify(pagos, never()).save(any());
    }

    @Test
    void unBoletoYaPagadoNoAbreOtroPago() {
        when(tickets.getTicket(1)).thenReturn(boleto("ACTIVE", 7));
        assertThrows(Errores.Conflicto.class, () -> service.iniciar(List.of(1), null));
    }

    @Test
    void siElClienteRecargaSeRetomaElMismoPago() {
        when(tickets.getTicket(1)).thenReturn(boleto("RESERVED", 7));
        Pago enCurso = pendiente();
        when(pagos.findByUserIdAndEstado(7, "PENDIENTE")).thenReturn(List.of(enCurso));

        assertSame(enCurso, service.iniciar(List.of(1), null));
        verify(pagos, never()).save(any());
    }

    @Test
    void conTarjetaAprobadaSeEmiteLaVenta() {
        Pago p = pendiente();
        tomarFunciona(p);
        when(ventas.registrarVentaWeb(any())).thenReturn(Map.of("id", 77));

        Pago r = service.pagarConPasarelaDePrueba(40, "APRO", "6176", "visa");

        assertEquals("APROBADO", r.getEstado());
        assertEquals(77, r.getSaleId());
        verify(ventas).registrarVentaWeb(argThat(v -> v.pagoId() == 40
                && v.monto().equals(new BigDecimal("18.50")) && v.medioPago().equals("Pasarela de prueba")));
    }

    @Test
    void unRechazoNoCierraElPagoYPermiteReintentar() {
        Pago p = pendiente();

        Pago r = service.pagarConPasarelaDePrueba(40, "FUND", "6176", "visa");

        assertEquals("PENDIENTE", r.getEstado());
        assertEquals("Fondos insuficientes", r.getDetalle());
        assertEquals(1, r.getIntentosRechazados());
        verifyNoInteractions(ventas);
    }

    @Test
    void siLaVentaYaNoSePuedeEmitirSeDevuelveElDinero() {
        Pago p = pendiente();
        tomarFunciona(p);
        when(ventas.registrarVentaWeb(any())).thenThrow(respuesta(409, "El boleto 1 ya fue pagado o no está disponible"));
        when(tickets.getTicket(1)).thenReturn(boleto("CANCELLED", 7));

        Pago r = service.pagarConPasarelaDePrueba(40, "APRO", "6176", "visa");

        assertEquals("REEMBOLSADO", r.getEstado());
        assertTrue(r.getMotivoReembolso().contains("ya fue pagado o no está disponible"));
        verify(pasarela).reembolsar(p);
    }

    @Test
    void siSaleServiceNoRespondeElPagoEsperaYLuegoSeReintenta() {
        Pago p = pendiente();
        tomarFunciona(p);
        when(ventas.registrarVentaWeb(any())).thenThrow(respuesta(503, "caído")).thenReturn(Map.of("id", 78));

        assertEquals("PROCESANDO", service.pagarConPasarelaDePrueba(40, "APRO", "6176", "visa").getEstado());
        verify(pasarela, never()).reembolsar(any());

        p.setActualizadoEn(LocalDateTime.now(RELOJ).minusMinutes(1));
        when(pagos.findByEstado("PROCESANDO")).thenReturn(List.of(p));
        service.revisar();

        assertEquals("APROBADO", p.getEstado());
        assertEquals(78, p.getSaleId());
    }

    @Test
    void dosConfirmacionesDelMismoPagoEmitenUnaSolaVenta() {
        Pago p = pendiente();
        tomarFunciona(p);
        when(ventas.registrarVentaWeb(any())).thenReturn(Map.of("id", 77));
        var aprobado = new com.cinema.payment.pasarela.Pasarela.ResultadoPago("MP-1",
                com.cinema.payment.pasarela.Pasarela.Resultado.APROBADO, "Pago aprobado", "visa •••• 6176",
                new BigDecimal("18.50"), "CINE-40");

        service.aplicar(p, aprobado);   // webhook
        service.aplicar(p, aprobado);   // retorno del cliente

        verify(ventas, times(1)).registrarVentaWeb(any());
    }

    @Test
    void anularLaVentaDevuelveElPago() {
        Pago p = pendiente();
        p.setEstado("APROBADO");
        p.setSaleId(77);
        p.setPagoExternoId("SIM-1");

        service.reembolsarPorAnulacion(40, 77, "Función cancelada");

        assertEquals("REEMBOLSADO", p.getEstado());
        assertEquals("Función cancelada", p.getMotivoReembolso());
        verifyNoInteractions(tickets);   // la venta ya liberó sus asientos
    }

    @Test
    void siLaPasarelaFallaLaDevolucionQuedaPendienteYSeReintenta() {
        Pago p = pendiente();
        p.setEstado("APROBADO");
        p.setSaleId(77);
        doThrow(new IllegalStateException("sin conexión")).doReturn("R-1").when(pasarela).reembolsar(any());

        service.reembolsarPorAnulacion(40, 77, "Venta anulada por cajero1");
        assertEquals("REEMBOLSO_PENDIENTE", p.getEstado());

        when(pagos.findByEstado("REEMBOLSO_PENDIENTE")).thenReturn(List.of(p));
        service.revisar();
        assertEquals("REEMBOLSADO", p.getEstado());
        assertEquals("R-1", p.getReembolsoId());
    }

    @Test
    void unPagoVencidoLiberaLasReservas() {
        Pago p = pendiente();
        p.setVenceEn(LocalDateTime.now(RELOJ).minusMinutes(1));
        when(pagos.findByEstado("PENDIENTE")).thenReturn(List.of(p));
        when(tickets.getTicket(1)).thenReturn(boleto("RESERVED", 7));

        service.revisar();

        assertEquals("EXPIRADO", p.getEstado());
        verify(tickets).cancel(1);
    }

    @Test
    void otroClienteNoVeElPago() {
        pendiente();
        SesionDePrueba.como(8, "cliente2", "CLIENT");
        assertThrows(org.springframework.security.access.AccessDeniedException.class, () -> service.consultar(40, null));
    }
}
