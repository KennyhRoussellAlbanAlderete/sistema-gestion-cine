package com.cinema.common.web;

/**
 * Excepciones de negocio con su código HTTP. Los servicios las lanzan y
 * {@link CommonExceptionAdvice} las traduce a una respuesta uniforme.
 */
public final class Errores {

    private Errores() {
    }

    /** 404: el recurso no existe. */
    public static class NoEncontrado extends RuntimeException {
        public NoEncontrado(String mensaje) {
            super(mensaje);
        }
    }

    /** 409: el estado actual impide la operación (asiento ocupado, venta ya cancelada...). */
    public static class Conflicto extends RuntimeException {
        public Conflicto(String mensaje) {
            super(mensaje);
        }
    }

    /** 400: datos o regla de negocio inválidos. */
    public static class ReglaNegocio extends RuntimeException {
        public ReglaNegocio(String mensaje) {
            super(mensaje);
        }
    }
}
