package com.cinema.access.dto;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class AccessResponseDTO {

    private Integer id;
    private Integer ticketId;
    private String movieTitle;
    private String room;
    private String seat;
    private String username;        // dueño del boleto
    private String validatedBy;     // portero que validó
    private LocalDateTime validatedAt;
    private String status;          // "GRANTED" o "DENIED"
    private String denialReason;
}
