package com.cinema.snack.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;

@Data
@Entity
@Table(name = "snack_products")
public class SnackProduct {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 100)
    @Column(nullable = false)
    private String name;

    @Size(max = 300)
    private String description;

    @NotNull(message = "El precio es obligatorio")
    @DecimalMin(value = "0.01")
    @Column(nullable = false)
    private BigDecimal price;

    @NotNull(message = "El stock es obligatorio")
    @Min(value = 0)
    @Column(nullable = false)
    private Integer stock;

    @NotBlank(message = "La categoría es obligatoria")
    @Column(nullable = false)
    private String category;

    @NotBlank
    @Pattern(regexp = "ACTIVE|INACTIVE")
    @Column(nullable = false)
    private String status = "ACTIVE";

    private String imageUrl;
}
