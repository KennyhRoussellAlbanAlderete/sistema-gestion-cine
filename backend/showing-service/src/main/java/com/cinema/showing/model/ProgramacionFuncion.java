package com.cinema.showing.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Plantilla de programación: "Horizonte Rojo, Sala 1, de lunes a domingo a las 8:30 p. m.".
 * El sistema genera con ella las funciones de los próximos días sin que el administrador
 * tenga que crearlas una por una.
 */
@Data
@Entity
@Table(name = "programaciones")
public class ProgramacionFuncion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @NotNull(message = "La película es obligatoria")
    @Column(nullable = false)
    private Integer movieId;

    @NotBlank(message = "El título de la película es obligatorio")
    @Column(nullable = false)
    private String movieTitle;

    @NotBlank(message = "La sala es obligatoria")
    @Size(max = 50)
    @Column(nullable = false)
    private String room;

    /** Días de la semana ISO: 1 = lunes ... 7 = domingo. */
    @NotEmpty(message = "Elige al menos un día de la semana")
    @Convert(converter = DiasSemanaConverter.class)
    @Column(nullable = false, length = 20)
    private List<@Min(1) @Max(7) Integer> dias;

    @NotNull(message = "La hora es obligatoria")
    @Column(nullable = false)
    private LocalTime showTime;

    @NotNull(message = "El precio es obligatorio")
    @DecimalMin(value = "0.01")
    @Column(nullable = false)
    private BigDecimal price;

    @NotNull(message = "La capacidad es obligatoria")
    @Min(1) @Max(500)
    @Column(nullable = false)
    private Integer capacity;

    /** Primer día en que se generan funciones. */
    @NotNull(message = "La fecha de inicio es obligatoria")
    @Column(nullable = false)
    private LocalDate desde;

    /** Último día (opcional): sin fecha, la película sigue en cartelera hasta desactivarla. */
    private LocalDate hasta;

    @Column(nullable = false)
    private Boolean activa = true;
}
