package com.cinema.common.web;

import feign.FeignException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

/**
 * Cuando otro microservicio responde con error (por ejemplo 409 "asiento ocupado"),
 * se devuelve el mismo código y mensaje al cliente en lugar de un 400 genérico.
 * Solo se registra en servicios que usan OpenFeign.
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class FeignExceptionAdvice {

    @ExceptionHandler(FeignException.class)
    public ResponseEntity<?> feign(FeignException e) {
        int status = e.status();
        if (status >= 400 && status < 500 && e.contentUTF8() != null && !e.contentUTF8().isBlank()) {
            return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(e.contentUTF8());
        }
        HttpStatus s = status >= 400 && status < 500 ? HttpStatus.valueOf(status) : HttpStatus.BAD_GATEWAY;
        return ResponseEntity.status(s).body(Map.of("status", s.value(),
                "error", "Un servicio relacionado no está disponible. Intente nuevamente."));
    }
}
