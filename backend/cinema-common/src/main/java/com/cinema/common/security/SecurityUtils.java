package com.cinema.common.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Arrays;
import java.util.Objects;

/**
 * Consultas sobre el usuario autenticado y reglas de propiedad de recursos.
 */
public final class SecurityUtils {

    private SecurityUtils() {
    }

    /** Usuario autenticado; lanza 403 si no hay uno. */
    public static UsuarioToken usuarioActual() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UsuarioToken u) {
            return u;
        }
        throw new AccessDeniedException("Se requiere autenticación");
    }

    /** Nombre del usuario para auditoría; "sistema" si no hay usuario. */
    public static String nombreActual() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getPrincipal() instanceof UsuarioToken u ? u.username() : "sistema";
    }

    public static boolean tieneAlgunRol(String... roles) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) {
            return false;
        }
        return auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(a -> Arrays.stream(roles).map(Roles::autoridad).anyMatch(a::equals));
    }

    public static boolean esInterno() {
        return tieneAlgunRol(Roles.INTERNAL);
    }

    /** Personal del cine que opera en nombre de clientes. */
    public static boolean esPersonal() {
        return tieneAlgunRol(Roles.ADMIN, Roles.CASHIER);
    }

    /**
     * Permite el acceso si el recurso pertenece al usuario, si quien llama es personal
     * (o uno de los roles adicionales indicados) o si es una llamada interna.
     */
    public static void verificarPropietario(Integer userIdDelRecurso, String... rolesAdicionales) {
        if (esInterno() || esPersonal() || (rolesAdicionales.length > 0 && tieneAlgunRol(rolesAdicionales))) {
            return;
        }
        UsuarioToken u = usuarioActual();
        if (u.id() == null || !Objects.equals(u.id(), userIdDelRecurso)) {
            throw new AccessDeniedException("No tiene permiso para acceder a este recurso");
        }
    }
}
