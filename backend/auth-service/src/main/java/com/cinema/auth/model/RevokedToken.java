package com.cinema.auth.model;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * Token JWT revocado por logout.
 *
 * El JWT en sí es stateless (no se puede "borrar" del lado del
 * servidor una vez emitido), así que para soportar un logout
 * real antes de la expiración natural del token, se mantiene
 * esta lista de tokens explícitamente invalidados. Cada request
 * autenticado verifica primero que el token no esté en esta
 * tabla antes de aceptarlo.
 */
@Data
@Entity
@Table(name = "revoked_tokens")
public class RevokedToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    // El JWT completo. Se indexa por unicidad para una búsqueda
    // rápida en cada request autenticado.
    @Column(unique = true, nullable = false, length = 512)
    private String token;

    @Column(nullable = false)
    private String username;

    @Column(nullable = false)
    private LocalDateTime revokedAt;

    // Fecha de expiración original del token. Permite, en una
    // tarea de limpieza futura, purgar registros de tokens que
    // ya habrían expirado de todas formas por tiempo.
    @Column(nullable = false)
    private LocalDateTime expiresAt;

    @PrePersist
    public void prePersist() {
        this.revokedAt = LocalDateTime.now();
    }
}
