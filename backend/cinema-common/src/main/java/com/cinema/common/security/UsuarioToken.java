package com.cinema.common.security;

/**
 * Identidad del usuario autenticado, obtenida del JWT. Es el "principal" que
 * reciben los controladores: la identidad nunca se toma del body de la petición.
 *
 * @param id       id del usuario (claim "uid"); null para llamadas internas sin usuario
 * @param username nombre de usuario (subject del token)
 * @param rol      autoridad con prefijo, p. ej. ROLE_CLIENT
 */
public record UsuarioToken(Integer id, String username, String rol) {

    public static final UsuarioToken SISTEMA = new UsuarioToken(null, "sistema", Roles.autoridad(Roles.INTERNAL));

    public boolean tieneRol(String rol) {
        return this.rol != null && this.rol.equals(Roles.autoridad(rol));
    }

    @Override
    public String toString() {
        return username;
    }
}
