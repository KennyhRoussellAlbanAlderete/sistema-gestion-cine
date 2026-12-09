package com.cinema.movie.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.Data;

@Data
@Entity
@Table(name = "movies")
public class Movie {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @NotBlank(message = "El título es obligatorio")
    @Size(max = 150)
    @Column(nullable = false)
    private String title;

    @NotBlank(message = "El género es obligatorio")
    @Column(nullable = false)
    private String genre;

    @NotNull(message = "La duración es obligatoria")
    @Min(value = 1)
    @Max(value = 600)
    @Column(nullable = false)
    private Integer duration;

    @Size(max = 500)
    private String description;

    @NotBlank(message = "El estado es obligatorio")
    @Pattern(regexp = "ACTIVE|INACTIVE")
    @Column(nullable = false)
    private String status = "ACTIVE";

    private String imageUrl;
}
