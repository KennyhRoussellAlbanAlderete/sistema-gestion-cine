package com.cinema.snack.service;

import com.cinema.common.security.SesionDePrueba;
import com.cinema.common.web.Errores;
import com.cinema.snack.kafka.AuditEventPublisher;
import com.cinema.snack.model.SnackOrder;
import com.cinema.snack.model.SnackOrderItem;
import com.cinema.snack.model.SnackProduct;
import com.cinema.snack.repository.SnackOrderRepository;
import com.cinema.snack.repository.SnackProductRepository;
import com.cinema.snack.service.SnackService.ItemPedido;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SnackServiceTest {

    @Mock SnackProductRepository productos;
    @Mock SnackOrderRepository pedidos;
    @Mock AuditEventPublisher audit;
    SnackService service;

    @BeforeEach
    void setUp() {
        service = new SnackService(productos, pedidos, audit);
        SesionDePrueba.como(7, "cliente1", "CLIENT");
    }

    @AfterEach
    void tearDown() {
        SesionDePrueba.limpiar();
    }

    private static SnackProduct producto(int id, String precio) {
        SnackProduct p = new SnackProduct();
        p.setId(id);
        p.setName("Producto " + id);
        p.setPrice(new BigDecimal(precio));
        p.setStock(10);
        p.setStatus("ACTIVE");
        return p;
    }

    private static SnackOrder pedido(String estado, int userId) {
        SnackOrderItem item = new SnackOrderItem();
        item.setSnackProductId(1);
        item.setQuantity(2);
        SnackOrder o = new SnackOrder();
        o.setId(5);
        o.setUserId(userId);
        o.setStatus(estado);
        o.setItems(List.of(item));
        return o;
    }

    @Test
    void elTotalSeCalculaEnElServidorYElPedidoQuedaPendiente() {
        when(productos.findById(1)).thenReturn(Optional.of(producto(1, "12.50")));
        when(productos.findById(2)).thenReturn(Optional.of(producto(2, "8.00")));
        when(productos.descontarStock(anyInt(), anyInt())).thenReturn(1);
        when(pedidos.save(any())).thenAnswer(i -> i.getArgument(0));

        SnackOrder o = service.createOrder(99, "otro", List.of(new ItemPedido(1, 2), new ItemPedido(2, 1)));

        assertEquals(new BigDecimal("33.00"), o.getTotal());
        assertEquals("PENDING", o.getStatus());
        assertEquals(7, o.getUserId()); // la identidad sale del token, no del body
    }

    @Test
    void sinStockSuficienteNoSeGuardaElPedido() {
        when(productos.findById(1)).thenReturn(Optional.of(producto(1, "5.00")));
        when(productos.descontarStock(1, 3)).thenReturn(0);

        assertThrows(Errores.Conflicto.class,
                () -> service.createOrder(null, null, List.of(new ItemPedido(1, 3))));
        verify(pedidos, never()).save(any());
    }

    @Test
    void rechazaCantidadesNegativasOCero() {
        assertThrows(Errores.ReglaNegocio.class,
                () -> service.createOrder(null, null, List.of(new ItemPedido(1, -5))));
        assertThrows(Errores.ReglaNegocio.class,
                () -> service.createOrder(null, null, List.of(new ItemPedido(1, 0))));
        verify(productos, never()).descontarStock(anyInt(), anyInt());
    }

    @Test
    void rechazaPedidosVacios() {
        assertThrows(Errores.ReglaNegocio.class, () -> service.createOrder(null, null, List.of()));
    }

    @Test
    void cancelarUnPedidoPendienteDevuelveElStock() {
        when(pedidos.findById(5)).thenReturn(Optional.of(pedido("PENDING", 7)));
        when(pedidos.save(any())).thenAnswer(i -> i.getArgument(0));

        SnackOrder o = service.cancelOrder(5);

        assertEquals("CANCELLED", o.getStatus());
        verify(productos).devolverStock(1, 2);
    }

    @Test
    void unPedidoCanceladoNoDevuelveStockDosVeces() {
        when(pedidos.findById(5)).thenReturn(Optional.of(pedido("CANCELLED", 7)));
        assertThrows(Errores.Conflicto.class, () -> service.cancelOrder(5));
        verify(productos, never()).devolverStock(anyInt(), anyInt());
    }

    @Test
    void clienteNoPuedeAnularUnPedidoPagado() {
        when(pedidos.findById(5)).thenReturn(Optional.of(pedido("CONFIRMED", 7)));
        assertThrows(Errores.Conflicto.class, () -> service.cancelOrder(5));
    }

    @Test
    void cajeroTampocoAnulaUnPedidoPagadoFueraDeSuVenta() {
        SesionDePrueba.como(2, "cajero1", "CASHIER");
        when(pedidos.findById(5)).thenReturn(Optional.of(pedido("CONFIRMED", 7)));
        assertThrows(Errores.Conflicto.class, () -> service.cancelOrder(5));
    }

    @Test
    void soloSeConfirmaUnPedidoPendiente() {
        when(pedidos.findById(5)).thenReturn(Optional.of(pedido("CANCELLED", 7)));
        assertThrows(Errores.Conflicto.class, () -> service.confirmOrder(5));
    }

    @Test
    void pedidosVencidosSeCancelanYDevuelvenStock() {
        when(pedidos.findByStatusAndCreatedAtBefore(eq("PENDING"), any()))
                .thenReturn(List.of(pedido("PENDING", 7)));
        when(pedidos.save(any())).thenAnswer(i -> i.getArgument(0));

        assertEquals(1, service.expirarPendientes(15));
        verify(productos).devolverStock(1, 2);
    }
}
