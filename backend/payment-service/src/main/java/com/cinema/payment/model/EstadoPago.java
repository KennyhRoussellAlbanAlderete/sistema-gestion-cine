package com.cinema.payment.model;

/**
 * Ciclo de vida de un pago.
 * <pre>
 * PENDIENTE ──(pasarela aprueba)──▶ PROCESANDO ──(venta emitida)──▶ APROBADO ──(venta anulada)──▶ REEMBOLSADO
 *     │                                 └──(la venta no se pudo emitir)──▶ REEMBOLSADO
 *     ├──(el cliente desiste)──▶ CANCELADO
 *     └──(vence sin pago)──▶ EXPIRADO
 * Si la pasarela no responde al devolver: REEMBOLSO_PENDIENTE, y la tarea periódica reintenta.
 * </pre>
 * Un intento rechazado no cierra el pago: el cliente puede probar con otra tarjeta mientras no venza.
 */
public final class EstadoPago {
    public static final String PENDIENTE = "PENDIENTE";
    public static final String PROCESANDO = "PROCESANDO";
    public static final String APROBADO = "APROBADO";
    public static final String CANCELADO = "CANCELADO";
    public static final String EXPIRADO = "EXPIRADO";
    public static final String REEMBOLSADO = "REEMBOLSADO";
    public static final String REEMBOLSO_PENDIENTE = "REEMBOLSO_PENDIENTE";

    private EstadoPago() {
    }
}
