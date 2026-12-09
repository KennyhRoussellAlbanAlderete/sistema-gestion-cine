package com.cinema.access.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AccessRequestDTO {

    @NotNull(message = "El ID del boleto es obligatorio")
    private Integer ticketId;

    // Se ignora al validar: el validador es siempre el usuario autenticado (JWT).
    // Se mantiene por compatibilidad con el frontend.
    private String validatedBy;
}
