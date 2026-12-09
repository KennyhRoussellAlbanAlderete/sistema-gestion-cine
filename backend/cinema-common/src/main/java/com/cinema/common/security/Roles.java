package com.cinema.common.security;

/**
 * Roles del sistema tal como viajan en el claim "role" del JWT.
 * INTERNAL no se asigna a usuarios: lo obtienen solo las llamadas entre
 * microservicios que presentan la clave interna (cabecera X-Internal-Key).
 */
public final class Roles {

    public static final String ADMIN = "ADMIN";
    public static final String CASHIER = "CASHIER";
    public static final String DOORMAN = "DOORMAN";
    public static final String CLIENT = "CLIENT";
    public static final String INTERNAL = "INTERNAL";

    public static final String PREFIJO = "ROLE_";

    private Roles() {
    }

    public static String autoridad(String rol) {
        return rol.startsWith(PREFIJO) ? rol : PREFIJO + rol;
    }
}
