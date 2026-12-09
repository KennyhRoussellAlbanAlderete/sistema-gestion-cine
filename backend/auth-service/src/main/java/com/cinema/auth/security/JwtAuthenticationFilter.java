package com.cinema.auth.security;

import com.cinema.auth.repository.RevokedTokenRepository;
import com.cinema.auth.repository.UserRepository;
import com.cinema.common.security.Roles;
import com.cinema.common.security.UsuarioToken;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Filtro propio de auth-service: además de validar la firma, comprueba que el token
 * no haya sido revocado y toma el rol vigente desde la base de datos (si un admin
 * cambia el rol de un usuario, aplica de inmediato en este servicio).
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtUtil jwtUtil;
    private final UserRepository users;
    private final RevokedTokenRepository revokedTokens;

    public JwtAuthenticationFilter(JwtUtil jwtUtil, UserRepository users, RevokedTokenRepository revokedTokens) {
        this.jwtUtil = jwtUtil;
        this.users = users;
        this.revokedTokens = revokedTokens;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            String token = header.substring(7);
            if (jwtUtil.isTokenValid(token) && !revokedTokens.existsByToken(TokenHash.sha256(token))) {
                users.findByUsername(jwtUtil.extractUsername(token))
                        .filter(u -> Boolean.TRUE.equals(u.getEnabled()))
                        .ifPresent(u -> {
                            String rol = Roles.autoridad(u.getRole());
                            SecurityContextHolder.getContext().setAuthentication(
                                    new UsernamePasswordAuthenticationToken(
                                            new UsuarioToken(u.getId(), u.getUsername(), rol), null,
                                            List.of(new SimpleGrantedAuthority(rol))));
                        });
            }
        }
        chain.doFilter(request, response);
    }
}
