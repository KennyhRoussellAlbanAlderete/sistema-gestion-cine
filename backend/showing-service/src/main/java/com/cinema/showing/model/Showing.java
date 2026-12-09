package com.cinema.showing.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

@Data
@Entity
@Table(name = "showings")
public class Showing {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    // Referencia al movie-service por ID (no hay FK entre microservicios)
    @NotNull(message = "El ID de la película es obligatorio")
    @Column(nullable = false)
    private Integer movieId;

    // Guardamos el título para mostrarlo sin consultar movie-service
    @NotBlank(message = "El título de la película es obligatorio")
    @Column(nullable = false)
    private String movieTitle;

    @NotBlank(message = "La sala es obligatoria")
    @Size(max = 50)
    @Column(nullable = false)
    private String room;

    @NotNull(message = "La fecha es obligatoria")
    @Column(nullable = false)
    private LocalDate showDate;

    @NotNull(message = "La hora es obligatoria")
    @Column(nullable = false)
    private LocalTime showTime;

    @NotNull(message = "La capacidad es obligatoria")
    @Min(value = 1)
    @Max(value = 500)
    @Column(nullable = false)
    private Integer capacity;

    @Column(nullable = false)
    private Integer availableSeats;

    @NotNull(message = "El precio es obligatorio")
    @DecimalMin(value = "0.01")
    @Column(nullable = false)
    private BigDecimal price;

    @NotBlank(message = "El estado es obligatorio")
    @Pattern(regexp = "SCHEDULED|CANCELLED|FINISHED")
    @Column(nullable = false)
    private String status = "SCHEDULED";

    // Al crear, los asientos disponibles = capacidad
    @PrePersist
    public void prePersist() {
        if (this.availableSeats == null) {
            this.availableSeats = this.capacity;
        }
    }
}
