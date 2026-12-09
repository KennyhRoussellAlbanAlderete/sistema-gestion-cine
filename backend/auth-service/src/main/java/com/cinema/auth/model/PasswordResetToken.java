package com.cinema.auth.model;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * Token temporal de un solo uso para recuperación de contraseña.
 *
 * Flujo: el usuario solicita el reset con su email -> se genera
 * un código aleatorio con vigencia corta (15 min por defecto) y
 * se envía por correo -> el usuario lo usa junto con su nueva
 * contraseña en /api/auth/reset-password -> el token se marca
 * como usado para que no pueda reutilizarse.
 */
@Data
@Entity
@Table(name = "password_reset_tokens")
public class PasswordResetToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    /** Hash SHA-256 de "usuario:código"; el código en claro solo viaja en el correo. */
    @Column(nullable = false, unique = true, length = 64)
    private String token;

    @Column(nullable = false)
    private String username;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime expiresAt;

    @Column(nullable = false)
    private boolean used = false;

    /** Intentos fallidos; al llegar al máximo el código se invalida (evita fuerza bruta). */
    @Column(nullable = false)
    private int intentos = 0;

    @PrePersist
    public void prePersist() {
        this.createdAt = LocalDateTime.now();
    }
}
