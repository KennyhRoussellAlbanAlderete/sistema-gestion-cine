package com.cinema.common.security;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.ArrayList;
import java.util.List;

/**
 * Utilidad para pruebas unitarias de los servicios: simula el usuario autenticado
 * sin levantar Spring ni generar tokens.
 */
public final class SesionDePrueba {

    private SesionDePrueba() {
    }

    public static void como(Integer id, String username, String rol) {
        como(id, username, rol, false);
    }

    public static void como(Integer id, String username, String rol, boolean llamadaInterna) {
        UsuarioToken u = new UsuarioToken(id, username, Roles.autoridad(rol));
        List<GrantedAuthority> autoridades = new ArrayList<>();
        autoridades.add(new SimpleGrantedAuthority(u.rol()));
        if (llamadaInterna) {
            autoridades.add(new SimpleGrantedAuthority(Roles.autoridad(Roles.INTERNAL)));
        }
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(u, null, autoridades));
    }

    public static void limpiar() {
        SecurityContextHolder.clearContext();
    }
}
