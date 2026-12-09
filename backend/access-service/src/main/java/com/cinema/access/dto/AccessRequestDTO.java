package com.cinema.access.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AccessRequestDTO {

    @NotNull(message = "El ID del boleto es obligatorio")
    private Integer ticketId;

    // Username del validador (portero). Puede enviarse explícitamente
    // o el servicio lo extrae del JWT si se omite.
    @NotBlank(message = "El validador es obligatorio")
    private String validatedBy;
}
