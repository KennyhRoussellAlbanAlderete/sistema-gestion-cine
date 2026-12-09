package com.cinema.common.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.Optional;

/**
 * Valida tokens emitidos por auth-service (HS256 con secreto compartido).
 */
public class JwtValidator {

    private final Key key;

    public JwtValidator(String secret) {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("jwt.secret debe tener al menos 32 bytes");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public Optional<UsuarioToken> validar(String token) {
        try {
            Claims c = Jwts.parserBuilder().setSigningKey(key).build().parseClaimsJws(token).getBody();
            String rol = c.get("role", String.class);
            if (c.getSubject() == null || rol == null) {
                return Optional.empty();
            }
            Number uid = c.get("uid", Number.class);
            return Optional.of(new UsuarioToken(uid == null ? null : uid.intValue(), c.getSubject(),
                    Roles.autoridad(rol)));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
