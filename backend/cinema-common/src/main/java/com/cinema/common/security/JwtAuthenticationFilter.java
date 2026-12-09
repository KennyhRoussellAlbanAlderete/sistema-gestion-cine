package com.cinema.common.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Autentica cada petición a partir del JWT y, si además trae una clave interna válida,
 * agrega la autoridad ROLE_INTERNAL (operaciones que solo otros microservicios pueden invocar).
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    public static final String CABECERA_INTERNA = "X-Internal-Key";

    private final JwtValidator validator;
    private final byte[] claveInterna;

    public JwtAuthenticationFilter(JwtValidator validator, String claveInterna) {
        this.validator = validator;
        this.claveInterna = claveInterna == null || claveInterna.isBlank()
                ? null : claveInterna.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        boolean interna = esLlamadaInterna(request.getHeader(CABECERA_INTERNA));
        Optional<UsuarioToken> usuario = Optional.empty();

        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            usuario = validator.validar(header.substring(7));
        }

        if (usuario.isPresent() || interna) {
            UsuarioToken principal = usuario.orElse(UsuarioToken.SISTEMA);
            List<GrantedAuthority> autoridades = new ArrayList<>();
            autoridades.add(new SimpleGrantedAuthority(principal.rol()));
            if (interna && !principal.tieneRol(Roles.INTERNAL)) {
                autoridades.add(new SimpleGrantedAuthority(Roles.autoridad(Roles.INTERNAL)));
            }
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(principal, null, autoridades));
        }
        chain.doFilter(request, response);
    }

    boolean esLlamadaInterna(String valor) {
        return claveInterna != null && valor != null
                && MessageDigest.isEqual(claveInterna, valor.getBytes(StandardCharsets.UTF_8));
    }
}
