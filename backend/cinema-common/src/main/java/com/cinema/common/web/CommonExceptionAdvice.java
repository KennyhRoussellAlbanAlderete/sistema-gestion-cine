package com.cinema.common.web;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

/**
 * Se evalúa antes que los manejadores propios de cada servicio, que capturan
 * RuntimeException como 400: así un acceso denegado responde 403 y no 400.
 * El formato {status, error} es el mismo que ya consumen los frontends.
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CommonExceptionAdvice {

    static ResponseEntity<Map<String, Object>> respuesta(HttpStatus status, String mensaje) {
        return ResponseEntity.status(status).body(Map.of("status", status.value(), "error", mensaje));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, Object>> prohibido(AccessDeniedException e) {
        return respuesta(HttpStatus.FORBIDDEN, "No tiene permiso para realizar esta operación");
    }

    @ExceptionHandler(Errores.NoEncontrado.class)
    public ResponseEntity<Map<String, Object>> noEncontrado(Errores.NoEncontrado e) {
        return respuesta(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler(Errores.Conflicto.class)
    public ResponseEntity<Map<String, Object>> conflicto(Errores.Conflicto e) {
        return respuesta(HttpStatus.CONFLICT, e.getMessage());
    }

    @ExceptionHandler(Errores.ReglaNegocio.class)
    public ResponseEntity<Map<String, Object>> reglaNegocio(Errores.ReglaNegocio e) {
        return respuesta(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, Object>> integridad(DataIntegrityViolationException e) {
        return respuesta(HttpStatus.CONFLICT, "La operación entra en conflicto con datos existentes");
    }
}
