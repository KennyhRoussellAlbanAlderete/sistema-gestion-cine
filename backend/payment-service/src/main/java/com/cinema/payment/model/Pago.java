package com.cinema.payment.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Data
@Entity
@Table(name = "pagos", indexes = @Index(name = "idx_pagos_estado", columnList = "estado"))
public class Pago {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false)
    private Integer userId;

    @Column(nullable = false, length = 60)
    private String username;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "pago_boletos", joinColumns = @JoinColumn(name = "pago_id"))
    @Column(name = "ticket_id")
    private List<Integer> ticketIds = new ArrayList<>();

    private Integer snackOrderId;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal monto;

    @Column(nullable = false, length = 3)
    private String moneda = "PEN";

    /** Resumen legible de lo que se cobra, p. ej. "2 entradas y dulcería". */
    @Column(nullable = false, length = 120)
    private String descripcion;

    /** Líneas del cobro ("título\tcantidad\tprecio unitario"), para el comprobante que ve el cliente. */
    @JsonIgnore
    @Column(length = 2000)
    private String conceptosTexto;

    @Column(nullable = false, length = 20)
    private String estado = EstadoPago.PENDIENTE;

    /** SIMULADO o MERCADOPAGO. */
    @Column(nullable = false, length = 20)
    private String proveedor;

    /** Referencia del checkout en la pasarela (en Mercado Pago, la preferencia). */
    @Column(length = 80)
    private String preferenciaId;

    /** Página de pago de la pasarela; vacía en la pasarela de prueba, que se muestra dentro de la web. */
    @Column(length = 500)
    private String urlPago;

    /** Id del cobro aprobado en la pasarela. */
    @Column(length = 40)
    private String pagoExternoId;

    /** Medio usado, p. ej. "visa •••• 6176". Nunca se guarda el número completo de la tarjeta. */
    @Column(length = 60)
    private String metodo;

    /** Último mensaje para el cliente o para soporte (motivo de rechazo, devolución, etc.). */
    @Column(length = 200)
    private String detalle;

    private int intentosRechazados;

    @Column(length = 40)
    private String ultimoRechazoId;

    /** Venta emitida en sale-service con este pago. */
    private Integer saleId;

    @Column(length = 60)
    private String reembolsoId;

    @Column(length = 200)
    private String motivoReembolso;

    @Column(nullable = false)
    private LocalDateTime creadoEn;

    @Column(nullable = false)
    private LocalDateTime actualizadoEn;

    @Column(nullable = false)
    private LocalDateTime venceEn;

    private LocalDateTime pagadoEn;
    private LocalDateTime reembolsadoEn;

    /** Última vez que se preguntó el estado a la pasarela (evita consultarla en cada refresco). */
    private LocalDateTime ultimaConsulta;

    @PrePersist
    void alCrear() {
        if (creadoEn == null) creadoEn = LocalDateTime.now();
        actualizadoEn = LocalDateTime.now();
    }

    @PreUpdate
    void alActualizar() {
        actualizadoEn = LocalDateTime.now();
    }

    @JsonProperty("conceptos")
    public List<Map<String, Object>> conceptos() {
        if (conceptosTexto == null || conceptosTexto.isBlank()) {
            return List.of();
        }
        return conceptosTexto.lines().map(l -> {
            String[] c = l.split("\t");
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("titulo", c[0]);
            m.put("cantidad", c.length > 1 ? Integer.valueOf(c[1]) : 1);
            m.put("precioUnitario", c.length > 2 ? new BigDecimal(c[2]) : null);
            return m;
        }).toList();
    }
}
