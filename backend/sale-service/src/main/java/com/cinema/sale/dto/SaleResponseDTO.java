package com.cinema.sale.dto;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class SaleResponseDTO {

    private Integer id;
    private Integer userId;
    private String username;
    private Integer cashierId;
    private String cashierName;
    private String saleType;       // TICKET, SNACK o MIXED
    private BigDecimal total;
    private String status;
    private String motivoAnulacion;
    private String medioPago;
    private Integer pagoId;
    private LocalDateTime createdAt;

    private List<SaleTicketDetail> tickets;
    private List<SaleSnackDetail> snacks;

    @Data
    public static class SaleTicketDetail {
        private Integer ticketId;
        private String movieTitle;
        private String room;
        private String showDate;
        private String showTime;
        private String seat;
        private BigDecimal price;
    }

    @Data
    public static class SaleSnackDetail {
        private Integer snackOrderId;
        private BigDecimal total;
        private List<SnackItem> items;
    }

    @Data
    public static class SnackItem {
        private Integer id;
        private String productName;
        private Integer quantity;
        private BigDecimal unitPrice;
        private BigDecimal subtotal;
    }
}
