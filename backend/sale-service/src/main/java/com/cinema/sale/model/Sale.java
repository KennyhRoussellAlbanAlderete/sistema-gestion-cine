package com.cinema.sale.model;

import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Entity
@Table(name = "sales")
public class Sale {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false)
    private Integer userId;

    @Column(nullable = false)
    private String username;

    @Column(nullable = false)
    private Integer cashierId;

    @Column(nullable = false)
    private String cashierName;

    // IDs de tickets incluidos en esta venta
    @ElementCollection
    @CollectionTable(name = "sale_tickets",
                     joinColumns = @JoinColumn(name = "sale_id"))
    @Column(name = "ticket_id")
    private List<Integer> ticketIds;

    // ID de orden de snacks (opcional)
    private Integer snackOrderId;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal ticketsTotal;

    @Column(precision = 10, scale = 2)
    private BigDecimal snacksTotal = BigDecimal.ZERO;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal total;

    // COMPLETED, CANCELLED, REFUNDED
    @Column(nullable = false)
    private String status = "COMPLETED";

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        this.createdAt = LocalDateTime.now();
    }

    /** Motivo de la anulación cuando la hace el sistema (por ejemplo, "Función cancelada"). */
    @Column(length = 120)
    private String motivoAnulacion;

    /** Cómo se cobró: "Caja" en boletería; el nombre de la pasarela en las compras web. */
    @Column(length = 30)
    private String medioPago;

    /** Pago de payment-service que originó la venta (solo compras web). Evita emitir dos ventas por un pago. */
    @Column(unique = true)
    private Integer pagoId;
}
