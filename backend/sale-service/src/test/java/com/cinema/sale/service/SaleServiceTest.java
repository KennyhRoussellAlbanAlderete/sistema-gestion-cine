package com.cinema.sale.service;

import com.cinema.common.security.SesionDePrueba;
import com.cinema.common.web.Errores;
import com.cinema.sale.client.SnackClient;
import com.cinema.sale.client.TicketClient;
import com.cinema.sale.kafka.AuditEventPublisher;
import com.cinema.sale.kafka.SaleEventProducer;
import com.cinema.sale.model.Sale;
import com.cinema.sale.repository.SaleRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SaleServiceTest {

    @Mock SaleRepository ventas;
    @Mock TicketClient tickets;
    @Mock SnackClient snacks;
    @Mock SaleEventProducer eventos;
    @Mock AuditEventPublisher audit;
    SaleService service;

    @BeforeEach
    void setUp() {
        service = new SaleService(ventas, tickets, snacks, eventos, audit);
        SesionDePrueba.como(2, "cajero1", "CASHIER");
    }

    @AfterEach
    void tearDown() {
        SesionDePrueba.limpiar();
    }

    private static Map<String, Object> boleto(String estado, int userId, String precio) {
        return Map.of("status", estado, "userId", userId, "price", precio);
    }

    @Test
    void ventaEnBoleteriaActivaLosBoletosConfirmaDulceriaYCalculaElTotal() {
        when(tickets.getTicket(1)).thenReturn(boleto("RESERVED", 7, "18.50"));
        when(tickets.getTicket(2)).thenReturn(boleto("RESERVED", 7, "18.50"));
        when(snacks.getSnackOrder(9)).thenReturn(Map.of("status", "PENDING", "userId", 7, "total", "20.00"));
        when(ventas.save(any())).thenAnswer(i -> i.getArgument(0));

        Sale venta = service.createSale(7, "cliente1", List.of(1, 2), 9);

        assertEquals(new BigDecimal("57.00"), venta.getTotal());
        assertEquals(7, venta.getUserId());
        assertEquals("cajero1", venta.getCashierName());
        assertEquals(SaleService.MEDIO_CAJA, venta.getMedioPago());
        assertNull(venta.getPagoId());
        verify(tickets).activate(1);
        verify(tickets).activate(2);
        verify(snacks).confirmSnackOrder(9);
    }

    @Test
    void unClienteNoRegistraVentasSinPagarEnLinea() {
        SesionDePrueba.como(7, "cliente1", "CLIENT");
        assertThrows(Errores.ReglaNegocio.class, () -> service.createSale(7, "cliente1", List.of(1), null));
        verifyNoInteractions(tickets, ventas);
    }

    @Test
    void elPagoAprobadoEmiteLaVentaWeb() {
        SesionDePrueba.limpiar();   // la llama payment-service, a veces desde una tarea sin usuario
        when(ventas.findByPagoId(30)).thenReturn(Optional.empty());
        when(tickets.getTicket(1)).thenReturn(boleto("RESERVED", 7, "18.50"));
        when(ventas.save(any())).thenAnswer(i -> i.getArgument(0));

        Sale venta = service.registrarVentaWeb(7, "cliente1", List.of(1), null, 30, new BigDecimal("18.50"), "Mercado Pago");

        assertEquals(SaleService.VENTA_WEB, venta.getCashierName());
        assertEquals(7, venta.getCashierId());
        assertEquals(30, venta.getPagoId());
        assertEquals("Mercado Pago", venta.getMedioPago());
        verify(tickets).activate(1);
    }

    @Test
    void unMismoPagoNoEmiteDosVentas() {
        Sale yaEmitida = new Sale();
        yaEmitida.setId(12);
        when(ventas.findByPagoId(30)).thenReturn(Optional.of(yaEmitida));

        assertSame(yaEmitida, service.registrarVentaWeb(7, "cliente1", List.of(1), null, 30, BigDecimal.TEN, "Mercado Pago"));
        verifyNoInteractions(tickets);
    }

    @Test
    void siElMontoPagadoNoCoincideNoSeEmiteLaVenta() {
        when(ventas.findByPagoId(30)).thenReturn(Optional.empty());
        when(tickets.getTicket(1)).thenReturn(boleto("RESERVED", 7, "18.50"));

        assertThrows(Errores.Conflicto.class, () ->
                service.registrarVentaWeb(7, "cliente1", List.of(1), null, 30, new BigDecimal("10.00"), "Mercado Pago"));
        verify(tickets, never()).activate(anyInt());
        verify(ventas, never()).save(any());
    }

    @Test
    void unBoletoYaPagadoNoSePuedeCobrarDeNuevo() {
        when(tickets.getTicket(1)).thenReturn(boleto("ACTIVE", 7, "18.50"));

        assertThrows(Errores.Conflicto.class, () -> service.createSale(7, "cliente1", List.of(1), null));
        verify(tickets, never()).activate(anyInt());
        verify(ventas, never()).save(any());
    }

    @Test
    void noSePuedeCobrarElBoletoDeOtroCliente() {
        when(tickets.getTicket(1)).thenReturn(boleto("RESERVED", 8, "18.50"));
        assertThrows(Errores.ReglaNegocio.class, () -> service.createSale(7, "cliente1", List.of(1), null));
    }

    @Test
    void rechazaBoletosRepetidos() {
        assertThrows(Errores.ReglaNegocio.class, () -> service.createSale(7, "cliente1", List.of(1, 1), null));
    }

    @Test
    void siFallaLaActivacionSeRevierteLoYaActivado() {
        when(tickets.getTicket(1)).thenReturn(boleto("RESERVED", 7, "10"));
        when(tickets.getTicket(2)).thenReturn(boleto("RESERVED", 7, "10"));
        when(tickets.activate(1)).thenReturn(boleto("ACTIVE", 7, "10"));
        when(tickets.activate(2)).thenThrow(new IllegalStateException("ticket-service caído"));

        assertThrows(IllegalStateException.class, () -> service.createSale(7, "cliente1", List.of(1, 2), null));
        verify(tickets).cancel(1);
        verify(ventas, never()).save(any());
    }

    @Test
    void anularUnaVentaCancelaBoletosYDulceria() {
        SesionDePrueba.como(2, "cajero1", "CASHIER");
        Sale venta = new Sale();
        venta.setId(4);
        venta.setStatus("COMPLETED");
        venta.setTicketIds(List.of(1));
        venta.setSnackOrderId(9);
        venta.setTotal(BigDecimal.TEN);
        when(ventas.findById(4)).thenReturn(Optional.of(venta));
        when(tickets.getTicket(1)).thenReturn(boleto("ACTIVE", 7, "10"));
        when(snacks.getSnackOrder(9)).thenReturn(Map.of("status", "CONFIRMED"));
        when(ventas.save(any())).thenAnswer(i -> i.getArgument(0));

        assertEquals("CANCELLED", service.cancelSale(4).getStatus());
        verify(tickets).cancel(1);
        verify(snacks).cancelSnackOrder(9);
        verify(eventos, never()).publicarVentaAnulada(any(), any(), any());
    }

    @Test
    void anularUnaVentaPagadaEnLineaPideLaDevolucion() {
        Sale venta = new Sale();
        venta.setId(5);
        venta.setStatus("COMPLETED");
        venta.setTicketIds(List.of(1));
        venta.setPagoId(30);
        venta.setTotal(BigDecimal.TEN);
        when(ventas.findById(5)).thenReturn(Optional.of(venta));
        when(tickets.getTicket(1)).thenReturn(boleto("ACTIVE", 7, "10"));
        when(ventas.save(any())).thenAnswer(i -> i.getArgument(0));

        service.cancelSale(5);

        verify(eventos).publicarVentaAnulada(eq(5), eq(30), any());
    }

    @Test
    void siNoSePuedePedirLaDevolucionLaVentaSigueVigente() {
        Sale venta = new Sale();
        venta.setId(5);
        venta.setStatus("COMPLETED");
        venta.setTicketIds(List.of());
        venta.setPagoId(30);
        when(ventas.findById(5)).thenReturn(Optional.of(venta));
        doThrow(new IllegalStateException("Kafka caído")).when(eventos).publicarVentaAnulada(any(), any(), any());

        assertThrows(IllegalStateException.class, () -> service.cancelSale(5));
        assertEquals("COMPLETED", venta.getStatus());
        verify(ventas, never()).save(any());
    }

    @Test
    void noSeAnulaUnaVentaConBoletosYaUsados() {
        Sale venta = new Sale();
        venta.setId(4);
        venta.setStatus("COMPLETED");
        venta.setTicketIds(List.of(1));
        when(ventas.findById(4)).thenReturn(Optional.of(venta));
        when(tickets.getTicket(1)).thenReturn(boleto("USED", 7, "10"));

        assertThrows(Errores.Conflicto.class, () -> service.cancelSale(4));
        verify(tickets, never()).cancel(anyInt());
    }

    @Test
    void noSeAnulaUnaVentaSiLaFuncionYaEmpezo() {
        SesionDePrueba.como(2, "cajero1", "CASHIER");
        Sale venta = new Sale();
        venta.setId(4);
        venta.setStatus("COMPLETED");
        venta.setTicketIds(List.of(1));
        when(ventas.findById(4)).thenReturn(Optional.of(venta));
        LocalDateTime haceUnaHora = LocalDateTime.now().minusHours(1);
        when(tickets.getTicket(1)).thenReturn(Map.of("status", "ACTIVE", "userId", 7, "price", "10",
                "showDate", haceUnaHora.toLocalDate().toString(),
                "showTime", haceUnaHora.toLocalTime().withNano(0).toString()));

        assertThrows(Errores.Conflicto.class, () -> service.cancelSale(4));
        verify(tickets, never()).cancel(anyInt());
    }

    @Test
    void soloSeEliminanVentasAnuladas() {
        SesionDePrueba.como(1, "admin", "ADMIN");
        Sale venta = new Sale();
        venta.setId(4);
        venta.setStatus("COMPLETED");
        when(ventas.findById(4)).thenReturn(Optional.of(venta));

        assertThrows(Errores.Conflicto.class, () -> service.deleteSale(4));
        verify(ventas, never()).delete(any());
    }

    @Test
    void alCancelarseLaFuncionSeAnulanSusVentasYReservas() {
        SesionDePrueba.limpiar();   // el aviso llega por Kafka, sin usuario
        when(tickets.getByShowing(50)).thenReturn(List.of(
                Map.of("id", 1, "status", "ACTIVE"), Map.of("id", 2, "status", "ACTIVE"),
                Map.of("id", 3, "status", "RESERVED"), Map.of("id", 5, "status", "CANCELLED")));
        Sale venta = new Sale();
        venta.setId(4);
        venta.setStatus("COMPLETED");
        venta.setTicketIds(List.of(1, 2));
        venta.setSnackOrderId(9);
        venta.setTotal(new BigDecimal("57.00"));
        when(ventas.findCompletadasConBoletos(List.of(1, 2))).thenReturn(List.of(venta));
        when(tickets.getTicket(1)).thenReturn(boleto("ACTIVE", 7, "18.50"));
        when(tickets.getTicket(2)).thenReturn(boleto("ACTIVE", 7, "18.50"));
        when(snacks.getSnackOrder(9)).thenReturn(Map.of("status", "CONFIRMED"));

        assertEquals(1, service.anularPorFuncionCancelada(50));

        verify(tickets).cancelarConMotivo(3, "Función cancelada");
        verify(tickets).cancelarConMotivo(1, "Función cancelada");
        verify(tickets).cancelarConMotivo(2, "Función cancelada");
        verify(tickets, never()).cancelarConMotivo(eq(5), any());
        verify(snacks).cancelSnackOrder(9);
        assertEquals("CANCELLED", venta.getStatus());
        assertEquals("Función cancelada", venta.getMotivoAnulacion());
    }

    @Test
    void siNoHayBoletosPagadosNoSeTocanLasVentas() {
        SesionDePrueba.limpiar();
        when(tickets.getByShowing(50)).thenReturn(List.of(Map.of("id", 3, "status", "CANCELLED")));

        assertEquals(0, service.anularPorFuncionCancelada(50));
        verify(ventas, never()).findCompletadasConBoletos(any());
    }
}
