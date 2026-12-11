package com.cinema.sale.service;

import com.cinema.sale.client.SnackClient;
import com.cinema.sale.client.TicketClient;
import com.cinema.sale.dto.SaleResponseDTO;
import com.cinema.sale.kafka.AuditEventPublisher;
import com.cinema.sale.kafka.SaleEventProducer;
import com.cinema.sale.model.Sale;
import com.cinema.sale.repository.SaleRepository;
import com.cinema.common.security.SecurityUtils;
import com.cinema.common.security.UsuarioToken;
import com.cinema.common.web.Errores;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Objects;
import java.util.List;
import java.util.Map;

@Service
public class SaleService {

    /** Nombre del canal para las compras que hace el cliente desde la web. */
    public static final String VENTA_WEB = "Venta web";

    public static final String COMPLETED = "COMPLETED";
    public static final String CANCELLED = "CANCELLED";
    private static final Logger log = LoggerFactory.getLogger(SaleService.class);

    private final SaleRepository saleRepository;
    private final TicketClient ticketClient;
    private final SnackClient snackClient;
    private final SaleEventProducer saleEventProducer;
    private final AuditEventPublisher auditEventPublisher;

    public SaleService(SaleRepository saleRepository, TicketClient ticketClient, SnackClient snackClient,
                       SaleEventProducer saleEventProducer, AuditEventPublisher auditEventPublisher) {
        this.saleRepository = saleRepository;
        this.ticketClient = ticketClient;
        this.snackClient = snackClient;
        this.saleEventProducer = saleEventProducer;
        this.auditEventPublisher = auditEventPublisher;
    }

    // ─── Lecturas enriquecidas (lo que consume el frontend) ───
    public List<SaleResponseDTO> getAllSales() {
        return saleRepository.findAllByOrderByCreatedAtDesc()
                .stream().map(this::mapToDTO).toList();
    }

    public SaleResponseDTO getSaleResponseById(Integer id) {
        Sale sale = getSaleById(id);
        SecurityUtils.verificarPropietario(sale.getUserId());
        return mapToDTO(sale);
    }

    public List<SaleResponseDTO> getSalesByUserDTO(Integer userId) {
        SecurityUtils.verificarPropietario(userId);
        return saleRepository.findByUserId(userId)
                .stream().map(this::mapToDTO).toList();
    }

    public List<SaleResponseDTO> getSalesByCashierDTO(Integer cashierId) {
        return saleRepository.findByCashierId(cashierId)
                .stream().map(this::mapToDTO).toList();
    }

    public BigDecimal getTotalRevenue() {
        BigDecimal total = saleRepository.getTotalRevenue();
        return total != null ? total : BigDecimal.ZERO;
    }

    public Long getTotalSales() {
        Long total = saleRepository.getTotalSales();
        return total != null ? total : 0L;
    }

    // ─── Acceso interno a la entidad cruda ─────────────────────
    public Sale getSaleById(Integer id) {
        return saleRepository.findById(id)
                .orElseThrow(() -> new Errores.NoEncontrado("Venta no encontrada: " + id));
    }

    public List<Sale> getSalesByUser(Integer userId) {
        return saleRepository.findByUserId(userId);
    }

    public List<Sale> getSalesByCashier(Integer cashierId) {
        return saleRepository.findByCashierId(cashierId);
    }

    /** Medio de pago de las ventas cobradas en boletería. */
    public static final String MEDIO_CAJA = "Caja";

    /**
     * Venta en boletería: el cajero (o admin) cobra en caja a nombre de un cliente.
     * Los clientes no registran ventas directamente: pagan en línea y payment-service,
     * con el pago aprobado, emite la venta con {@link #registrarVentaWeb}.
     */
    public Sale createSale(Integer userId, String username, List<Integer> ticketIds, Integer snackOrderId) {
        if (!SecurityUtils.esPersonal()) {
            throw new Errores.ReglaNegocio("Las compras de clientes se pagan en línea");
        }
        if (userId == null || username == null || username.isBlank()) {
            throw new Errores.ReglaNegocio("Indique el cliente de la venta");
        }
        UsuarioToken actual = SecurityUtils.usuarioActual();
        return registrar(userId, username, ticketIds, snackOrderId,
                actual.id(), actual.username(), MEDIO_CAJA, null, null);
    }

    /**
     * Venta web, la emite payment-service cuando la pasarela aprueba el pago.
     * Es idempotente por pago: si llega dos veces (webhook y retorno del cliente), devuelve la misma venta.
     * Si el total ya no coincide con lo cobrado, no emite nada y payment-service devuelve el dinero.
     */
    public Sale registrarVentaWeb(Integer userId, String username, List<Integer> ticketIds, Integer snackOrderId,
                                  Integer pagoId, BigDecimal montoPagado, String medioPago) {
        if (pagoId == null || montoPagado == null) {
            throw new Errores.ReglaNegocio("Falta el pago de la venta web");
        }
        var existente = saleRepository.findByPagoId(pagoId);
        if (existente.isPresent()) {
            return existente.get();
        }
        return registrar(userId, username, ticketIds, snackOrderId,
                userId, VENTA_WEB, medioPago, pagoId, montoPagado);
    }

    /**
     * Valida que cada boleto esté reservado (sin pagar) y sea del cliente, y que la orden de
     * dulcería esté pendiente; recién entonces activa los boletos y confirma la orden.
     * Si algo falla a mitad de camino, deshace lo ya hecho.
     */
    private Sale registrar(Integer userId, String username, List<Integer> ticketIds, Integer snackOrderId,
                           Integer cashierId, String cashierName, String medioPago,
                           Integer pagoId, BigDecimal montoEsperado) {
        List<Integer> boletos = ticketIds == null ? List.of() : ticketIds;
        if (boletos.isEmpty() && snackOrderId == null) {
            throw new Errores.ReglaNegocio("La venta debe incluir al menos un boleto o una orden de dulcería");
        }
        if (new HashSet<>(boletos).size() != boletos.size()) {
            throw new Errores.ReglaNegocio("Hay boletos repetidos en la venta");
        }

        BigDecimal ticketsTotal = BigDecimal.ZERO;
        for (Integer ticketId : boletos) {
            Map<String, Object> ticket = ticketClient.getTicket(ticketId);
            if (!"RESERVED".equals(ticket.get("status"))) {
                throw new Errores.Conflicto("El boleto " + ticketId + " ya fue pagado o no está disponible");
            }
            if (!Objects.equals(toInteger(ticket.get("userId")), userId)) {
                throw new Errores.ReglaNegocio("El boleto " + ticketId + " no pertenece al cliente de la venta");
            }
            ticketsTotal = ticketsTotal.add(new BigDecimal(String.valueOf(ticket.get("price"))));
        }

        BigDecimal snacksTotal = BigDecimal.ZERO;
        if (snackOrderId != null) {
            Map<String, Object> snackOrder = snackClient.getSnackOrder(snackOrderId);
            if (!"PENDING".equals(snackOrder.get("status"))) {
                throw new Errores.Conflicto("La orden de dulcería " + snackOrderId + " ya fue pagada o cancelada");
            }
            if (!Objects.equals(toInteger(snackOrder.get("userId")), userId)) {
                throw new Errores.ReglaNegocio("La orden de dulcería no pertenece al cliente de la venta");
            }
            snacksTotal = new BigDecimal(String.valueOf(snackOrder.get("total")));
        }
        if (montoEsperado != null && ticketsTotal.add(snacksTotal).compareTo(montoEsperado) != 0) {
            throw new Errores.Conflicto("El monto pagado (S/ " + montoEsperado + ") no coincide con el total de la compra (S/ "
                    + ticketsTotal.add(snacksTotal) + ")");
        }

        List<Integer> activados = new ArrayList<>();
        boolean snackConfirmado = false;
        Sale savedSale;
        try {
            for (Integer ticketId : boletos) {
                ticketClient.activate(ticketId);
                activados.add(ticketId);
            }
            if (snackOrderId != null) {
                snackClient.confirmSnackOrder(snackOrderId);
                snackConfirmado = true;
            }

            Sale sale = new Sale();
            sale.setUserId(userId);
            sale.setUsername(username);
            // En boletería, quien cobra; en la web, el canal "Venta web" (cashier_id guarda al propio cliente)
            sale.setCashierId(cashierId);
            sale.setCashierName(cashierName);
            sale.setMedioPago(medioPago);
            sale.setPagoId(pagoId);
            sale.setTicketIds(new ArrayList<>(boletos));
            sale.setSnackOrderId(snackOrderId);
            sale.setTicketsTotal(ticketsTotal);
            sale.setSnacksTotal(snacksTotal);
            sale.setTotal(ticketsTotal.add(snacksTotal));
            sale.setStatus(COMPLETED);
            savedSale = saleRepository.save(sale);
        } catch (RuntimeException e) {
            log.error("Venta fallida; se revierten {} boletos activados y la dulcería={}", activados.size(),
                    snackConfirmado, e);
            revertir(activados, snackConfirmado ? snackOrderId : null);
            throw e;
        }

        saleEventProducer.publicarVentaCompletada(savedSale.getId(), boletos);
        String detalle = pagoId == null
                ? "Venta registrada por " + cashierName + " para " + username
                : "Venta web de " + username + " pagada con " + medioPago + " (pago #" + pagoId + ")";
        auditEventPublisher.publicar("Sale", String.valueOf(savedSale.getId()), "CREATE",
                pagoId == null ? cashierName : username, detalle + " - total S/" + savedSale.getTotal());
        return savedSale;
    }

    /**
     * Anula la venta y deshace sus efectos: cancela los boletos (libera los asientos) y la
     * orden de dulcería (devuelve el stock). No procede si algún boleto ya se usó.
     */
    public Sale cancelSale(Integer id) {
        Sale sale = getSaleById(id);
        if (!COMPLETED.equals(sale.getStatus())) {
            throw new Errores.Conflicto("La venta no se puede anular (estado " + sale.getStatus() + ")");
        }
        List<Integer> boletos = sale.getTicketIds() == null ? List.of() : sale.getTicketIds();
        List<Integer> porCancelar = new ArrayList<>();
        for (Integer ticketId : boletos) {
            Map<String, Object> ticket = ticketClient.getTicket(ticketId);
            Object estado = ticket.get("status");
            if ("USED".equals(estado)) {
                throw new Errores.Conflicto("No se puede anular: el boleto " + ticketId + " ya fue usado");
            }
            if (!"CANCELLED".equals(estado) && funcionYaEmpezo(ticket)) {
                throw new Errores.Conflicto("No se puede anular: la función del boleto " + ticketId + " ya empezó");
            }
            if (!"CANCELLED".equals(estado)) {
                porCancelar.add(ticketId);
            }
        }
        porCancelar.forEach(ticketClient::cancel);
        if (sale.getSnackOrderId() != null
                && !"CANCELLED".equals(snackClient.getSnackOrder(sale.getSnackOrderId()).get("status"))) {
            snackClient.cancelSnackOrder(sale.getSnackOrderId());
        }

        if (sale.getPagoId() != null) {
            saleEventProducer.publicarVentaAnulada(sale.getId(), sale.getPagoId(),
                    "Venta anulada por " + SecurityUtils.nombreActual());
        }
        sale.setStatus(CANCELLED);
        Sale saved = saleRepository.save(sale);
        auditEventPublisher.publicar("Sale", String.valueOf(saved.getId()), "UPDATE",
                SecurityUtils.nombreActual(), "Venta anulada - total S/" + saved.getTotal());
        return saved;
    }

    /**
     * Llamado al recibir "funcion-cancelada": anula las ventas que incluyen boletos de esa función
     * (con su dulcería, que era para esa función) y cancela las reservas que aún no se pagaron.
     * Es idempotente: si el evento llega dos veces, la segunda no cambia nada.
     *
     * @return cuántas ventas se anularon
     */
    public int anularPorFuncionCancelada(Integer showingId) {
        String motivo = "Función cancelada";
        List<Map<String, Object>> boletos = ticketClient.getByShowing(showingId);
        List<Integer> pagados = new ArrayList<>();
        for (Map<String, Object> b : boletos) {
            Integer id = toInteger(b.get("id"));
            if ("RESERVED".equals(b.get("status"))) {
                ticketClient.cancelarConMotivo(id, motivo);
            } else if ("ACTIVE".equals(b.get("status"))) {
                pagados.add(id);
            }
        }
        if (pagados.isEmpty()) {
            return 0;
        }
        int anuladas = 0;
        RuntimeException primerError = null;
        for (Sale venta : saleRepository.findCompletadasConBoletos(pagados)) {
            try {
                if (anularPorSistema(venta, motivo)) {
                    anuladas++;
                }
            } catch (RuntimeException e) {
                // Se sigue con las demás; al relanzar, Kafka reintenta y las ya anuladas se omiten.
                log.error("No se pudo anular la venta {} de la función cancelada {}: {}", venta.getId(), showingId, e.getMessage());
                if (primerError == null) primerError = e;
            }
        }
        if (primerError != null) {
            throw primerError;
        }
        return anuladas;
    }

    /** @return false si la venta necesita revisión manual (alguien ya entró a la sala con ella). */
    private boolean anularPorSistema(Sale venta, String motivo) {
        List<Integer> ids = venta.getTicketIds() == null ? List.of() : venta.getTicketIds();
        Map<Integer, Object> estados = new java.util.LinkedHashMap<>();
        for (Integer ticketId : ids) {
            estados.put(ticketId, ticketClient.getTicket(ticketId).get("status"));
        }
        if (estados.containsValue("USED")) {
            // Si la función se cancela cuando ya había gente en la sala, la devolución la decide una persona.
            auditEventPublisher.publicar("Sale", String.valueOf(venta.getId()), "UPDATE", "sistema",
                    "Función cancelada con boletos ya usados: la venta requiere revisión manual");
            log.warn("Venta {} no anulada automáticamente: tiene boletos ya usados", venta.getId());
            return false;
        }
        estados.forEach((ticketId, estado) -> {
            if ("ACTIVE".equals(estado) || "RESERVED".equals(estado)) {
                ticketClient.cancelarConMotivo(ticketId, motivo);
            }
        });
        if (venta.getSnackOrderId() != null
                && !"CANCELLED".equals(snackClient.getSnackOrder(venta.getSnackOrderId()).get("status"))) {
            snackClient.cancelSnackOrder(venta.getSnackOrderId());
        }
        if (venta.getPagoId() != null) {
            saleEventProducer.publicarVentaAnulada(venta.getId(), venta.getPagoId(), motivo);
        }
        venta.setStatus(CANCELLED);
        venta.setMotivoAnulacion(motivo);
        saleRepository.save(venta);
        auditEventPublisher.publicar("Sale", String.valueOf(venta.getId()), "UPDATE", "sistema",
                "Venta anulada automáticamente (" + motivo + ") - total S/" + venta.getTotal());
        return true;
    }

    /**
     * Solo se eliminan ventas anuladas: borrar una venta vigente haría desaparecer un cobro
     * real y dejaría sus boletos pagados sin respaldo.
     */
    public void deleteSale(Integer id) {
        Sale sale = getSaleById(id);
        if (!CANCELLED.equals(sale.getStatus())) {
            throw new Errores.Conflicto("Primero anula la venta; solo se eliminan ventas anuladas");
        }
        saleRepository.delete(sale);
        auditEventPublisher.publicar("Sale", String.valueOf(id), "DELETE", SecurityUtils.nombreActual(),
                "Venta eliminada - total S/" + sale.getTotal());
    }

    private void revertir(List<Integer> ticketIds, Integer snackOrderId) {
        for (Integer id : ticketIds) {
            try {
                ticketClient.cancel(id);
            } catch (RuntimeException ex) {
                log.error("No se pudo revertir el boleto {}", id, ex);
            }
        }
        if (snackOrderId != null) {
            try {
                snackClient.cancelSnackOrder(snackOrderId);
            } catch (RuntimeException ex) {
                log.error("No se pudo revertir la orden de dulcería {}", snackOrderId, ex);
            }
        }
    }

    // ─── Mapper: entidad Sale → DTO enriquecido vía Feign ──────
    private SaleResponseDTO mapToDTO(Sale sale) {
        SaleResponseDTO dto = new SaleResponseDTO();
        dto.setId(sale.getId());
        dto.setUserId(sale.getUserId());
        dto.setUsername(sale.getUsername());
        dto.setCashierId(sale.getCashierId());
        dto.setCashierName(sale.getCashierName());
        dto.setTotal(sale.getTotal());
        dto.setStatus(sale.getStatus());
        dto.setMotivoAnulacion(sale.getMotivoAnulacion());
        dto.setMedioPago(sale.getMedioPago());
        dto.setPagoId(sale.getPagoId());
        dto.setCreatedAt(sale.getCreatedAt());

        // Detalle de boletos (vía Feign a ticket-service)
        List<SaleResponseDTO.SaleTicketDetail> ticketDetails = new ArrayList<>();
        boolean hasTickets = sale.getTicketIds() != null
                && !sale.getTicketIds().isEmpty();

        if (hasTickets) {
            for (Integer ticketId : sale.getTicketIds()) {
                try {
                    Map<String, Object> ticket = ticketClient.getTicket(ticketId);
                    if (ticket != null) {
                        SaleResponseDTO.SaleTicketDetail td =
                                new SaleResponseDTO.SaleTicketDetail();
                        td.setTicketId(ticketId);
                        td.setMovieTitle((String) ticket.get("movieTitle"));
                        td.setRoom((String) ticket.get("room"));
                        td.setShowDate((String) ticket.get("showDate"));
                        td.setShowTime((String) ticket.get("showTime"));
                        td.setSeat((String) ticket.get("seat"));
                        td.setPrice(new BigDecimal(
                                ticket.get("price").toString()));
                        ticketDetails.add(td);
                    }
                } catch (Exception ignored) {
                    // Si ticket-service no responde, se omite ese detalle
                    // sin romper la carga del resto de la venta
                }
            }
        }
        dto.setTickets(ticketDetails);

        // Detalle de dulcería (vía Feign a snack-service)
        List<SaleResponseDTO.SaleSnackDetail> snackDetails = new ArrayList<>();
        boolean hasSnacks = sale.getSnackOrderId() != null;

        if (hasSnacks) {
            try {
                Map<String, Object> order =
                        snackClient.getSnackOrder(sale.getSnackOrderId());
                if (order != null) {
                    SaleResponseDTO.SaleSnackDetail sd =
                            new SaleResponseDTO.SaleSnackDetail();
                    sd.setSnackOrderId(sale.getSnackOrderId());
                    sd.setTotal(new BigDecimal(order.get("total").toString()));

                    List<SaleResponseDTO.SnackItem> items = new ArrayList<>();
                    Object rawItems = order.get("items");
                    if (rawItems instanceof List<?> list) {
                        for (Object o : list) {
                            if (o instanceof Map<?, ?> item) {
                                SaleResponseDTO.SnackItem si =
                                        new SaleResponseDTO.SnackItem();
                                si.setId(toInteger(item.get("id")));
                                si.setProductName(
                                        (String) item.get("productName"));
                                si.setQuantity(toInteger(item.get("quantity")));
                                si.setUnitPrice(new BigDecimal(
                                        item.get("unitPrice").toString()));
                                si.setSubtotal(new BigDecimal(
                                        item.get("subtotal").toString()));
                                items.add(si);
                            }
                        }
                    }
                    sd.setItems(items);
                    snackDetails.add(sd);
                }
            } catch (Exception ignored) {
                // Si snack-service no responde, se omite ese detalle
                // sin romper la carga del resto de la venta
            }
        }
        dto.setSnacks(snackDetails);

        // saleType calculado según lo que realmente contiene la venta
        if (hasTickets && hasSnacks) {
            dto.setSaleType("MIXED");
        } else if (hasTickets) {
            dto.setSaleType("TICKET");
        } else if (hasSnacks) {
            dto.setSaleType("SNACK");
        } else {
            dto.setSaleType("TICKET");
        }

        return dto;
    }

    /** true si la fecha y hora de la función ya pasaron; si no vienen en la respuesta, no bloquea. */
    boolean funcionYaEmpezo(Map<String, Object> ticket) {
        try {
            LocalDateTime inicio = LocalDateTime.of(
                    LocalDate.parse(String.valueOf(ticket.get("showDate"))),
                    LocalTime.parse(String.valueOf(ticket.get("showTime"))));
            return !inicio.isAfter(LocalDateTime.now());
        } catch (RuntimeException e) {
            return false;
        }
    }

    private Integer toInteger(Object value) {
        if (value == null) return null;
        if (value instanceof Integer i) return i;
        return Integer.parseInt(value.toString());
    }
}

