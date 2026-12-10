package com.cinema.common.security;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Respuestas 401/403 escritas directamente, con el mismo formato {status, error} que el resto.
 *
 * Por defecto Spring responde 403 con sendError(), lo que reenvía la petición a /error; ese
 * reenvío ya no lleva la autenticación del JWT y terminaba devolviendo 401 en lugar de 403.
 */
public final class RespuestasSeguridad {

    private RespuestasSeguridad() {}

    public static AuthenticationEntryPoint noAutenticado() {
        return (request, response, ex) -> escribir(response, HttpStatus.UNAUTHORIZED, "Debe iniciar sesión");
    }

    public static AccessDeniedHandler accesoDenegado() {
        return (request, response, ex) ->
                escribir(response, HttpStatus.FORBIDDEN, "No tiene permiso para realizar esta operación");
    }

    private static void escribir(HttpServletResponse response, HttpStatus status, String mensaje) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"status\":" + status.value() + ",\"error\":\"" + mensaje + "\"}");
    }
}
