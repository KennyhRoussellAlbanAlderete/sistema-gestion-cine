package com.cinema.sale.service;

import com.cinema.sale.client.SnackClient;
import com.cinema.sale.client.TicketClient;
import com.cinema.sale.dto.SaleResponseDTO;
import com.cinema.sale.kafka.AuditEventPublisher;
import com.cinema.sale.kafka.SaleEventProducer;
import com.cinema.sale.model.Sale;
import com.cinema.sale.repository.SaleRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class SaleService {

    @Autowired
    private SaleRepository saleRepository;

    @Autowired
    private TicketClient ticketClient;  // ✅ Feign

    @Autowired
    private SnackClient snackClient;    // ✅ Feign

    @Autowired
    private SaleEventProducer saleEventProducer;

    @Autowired
    private AuditEventPublisher auditEventPublisher;

    // ─── Lecturas enriquecidas (lo que consume el frontend) ───
    public List<SaleResponseDTO> getAllSales() {
        return saleRepository.findAllByOrderByCreatedAtDesc()
                .stream().map(this::mapToDTO).toList();
    }

    public SaleResponseDTO getSaleResponseById(Integer id) {
        return mapToDTO(getSaleById(id));
    }

    public List<SaleResponseDTO> getSalesByUserDTO(Integer userId) {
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
                .orElseThrow(() -> new RuntimeException(
                        "Venta no encontrada: " + id));
    }

    public List<Sale> getSalesByUser(Integer userId) {
        return saleRepository.findByUserId(userId);
    }

    public List<Sale> getSalesByCashier(Integer cashierId) {
        return saleRepository.findByCashierId(cashierId);
    }

    public Sale createSale(Integer userId, String username,
                           Integer cashierId, String cashierName,
                           List<Integer> ticketIds, Integer snackOrderId) {

        boolean hasTickets = ticketIds != null && !ticketIds.isEmpty();
        boolean hasSnacks = snackOrderId != null;

        if (!hasTickets && !hasSnacks) {
            throw new RuntimeException(
                    "La venta debe incluir al menos un boleto o una orden de dulcería");
        }

        // ✅ Feign llama al ticket-service para obtener precio de cada ticket
        BigDecimal ticketsTotal = BigDecimal.ZERO;
        if (hasTickets) {
            for (Integer ticketId : ticketIds) {
                Map<String, Object> ticket = ticketClient.getTicket(ticketId);
                if (ticket == null) {
                    throw new RuntimeException("Ticket no encontrado: " + ticketId);
                }
                ticketsTotal = ticketsTotal.add(
                        new BigDecimal(ticket.get("price").toString()));
            }
        }

        // ✅ Feign llama al snack-service si hay orden de snacks
        BigDecimal snacksTotal = BigDecimal.ZERO;
        if (hasSnacks) {
            Map<String, Object> snackOrder = snackClient.getSnackOrder(snackOrderId);
            if (snackOrder != null) {
                snacksTotal = new BigDecimal(snackOrder.get("total").toString());
                snackClient.confirmSnackOrder(snackOrderId);
            }
        }

        Sale sale = new Sale();
        sale.setUserId(userId);
        sale.setUsername(username);
        sale.setCashierId(cashierId);
        sale.setCashierName(cashierName);
        sale.setTicketIds(ticketIds);
        sale.setSnackOrderId(snackOrderId);
        sale.setTicketsTotal(ticketsTotal);
        sale.setSnacksTotal(snacksTotal);
        sale.setTotal(ticketsTotal.add(snacksTotal));
        sale.setStatus("COMPLETED");

        Sale savedSale = saleRepository.save(sale);

        // Publicar evento Kafka (lógica de negocio existente)
        saleEventProducer.publicarVentaCompletada(savedSale.getId(), ticketIds);

        // Publicar evento de auditoría
        auditEventPublisher.publicar("Sale", String.valueOf(savedSale.getId()),
                "CREATE", username,
                "Venta registrada por " + cashierName + " - total S/"
                        + savedSale.getTotal());

        return savedSale;
    }

    public Sale cancelSale(Integer id) {
        Sale sale = getSaleById(id);
        if ("CANCELLED".equals(sale.getStatus())) {
            throw new RuntimeException("La venta ya está cancelada");
        }
        sale.setStatus("CANCELLED");
        Sale saved = saleRepository.save(sale);

        auditEventPublisher.publicar("Sale", String.valueOf(saved.getId()),
                "UPDATE", sale.getCashierName(),
                "Venta cancelada - total S/" + saved.getTotal());

        return saved;
    }

    public void deleteSale(Integer id) {
        Sale sale = getSaleById(id);
        saleRepository.delete(sale);

        auditEventPublisher.publicar("Sale", String.valueOf(id),
                "DELETE", sale.getCashierName(),
                "Venta eliminada - total S/" + sale.getTotal());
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

    private Integer toInteger(Object value) {
        if (value == null) return null;
        if (value instanceof Integer i) return i;
        return Integer.parseInt(value.toString());
    }
}

