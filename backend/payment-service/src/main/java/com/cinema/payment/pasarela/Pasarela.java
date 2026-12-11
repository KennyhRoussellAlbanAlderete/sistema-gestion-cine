package com.cinema.payment.pasarela;

import com.cinema.payment.model.Pago;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** Lo que el sistema necesita de una pasarela de pagos; hay una implementación por proveedor. */
public interface Pasarela {

    /** Código guardado en el pago: SIMULADO o MERCADOPAGO. */
    String codigo();

    /** Nombre para mostrar y para la venta (medio de pago). */
    String nombre();

    /** Abre el cobro en la pasarela. */
    Checkout crear(Pago pago, List<Concepto> conceptos);

    /**
     * Pregunta a la pasarela cómo va el cobro. Con {@code pagoExternoId} consulta ese intento;
     * sin él, busca por la referencia del pago. Vacío si todavía no hay intentos.
     */
    Optional<ResultadoPago> consultar(Pago pago, String pagoExternoId);

    /** Devuelve el total cobrado; retorna el id de la devolución en la pasarela. */
    String reembolsar(Pago pago);

    record Concepto(String id, String titulo, int cantidad, BigDecimal precioUnitario) {
    }

    record Checkout(String referencia, String url) {
    }

    enum Resultado { APROBADO, RECHAZADO, PENDIENTE, REEMBOLSADO }

    /**
     * @param referenciaExterna la referencia con la que se abrió el cobro ("CINE-{id}")
     */
    record ResultadoPago(String pagoExternoId, Resultado resultado, String detalle, String metodo,
                         BigDecimal monto, String referenciaExterna) {
    }

    /** La pasarela no respondió o rechazó la operación. */
    class PasarelaException extends RuntimeException {
        public PasarelaException(String mensaje, Throwable causa) {
            super(mensaje, causa);
        }

        public PasarelaException(String mensaje) {
            super(mensaje);
        }
    }

    static String referencia(Pago pago) {
        return "CINE-" + pago.getId();
    }

    static Integer idDesdeReferencia(String referencia) {
        if (referencia == null || !referencia.startsWith("CINE-")) {
            return null;
        }
        try {
            return Integer.valueOf(referencia.substring(5));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
