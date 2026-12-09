package com.cinema.common.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

class SeguridadComunTest {

    private static final String SECRETO = "clave-de-pruebas-con-mas-de-32-bytes-de-largo";
    private final JwtValidator validator = new JwtValidator(SECRETO);
    private final JwtAuthenticationFilter filtro = new JwtAuthenticationFilter(validator, "clave-interna");

    private static String token(String usuario, String rol, Integer uid, String secreto) {
        var b = Jwts.builder().setSubject(usuario).claim("role", rol)
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + 60_000));
        if (uid != null) {
            b.claim("uid", uid);
        }
        return b.signWith(Keys.hmacShaKeyFor(secreto.getBytes(StandardCharsets.UTF_8)), SignatureAlgorithm.HS256)
                .compact();
    }

    private Authentication autenticar(String bearer, String claveInterna) throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest();
        if (bearer != null) {
            req.addHeader("Authorization", "Bearer " + bearer);
        }
        if (claveInterna != null) {
            req.addHeader(JwtAuthenticationFilter.CABECERA_INTERNA, claveInterna);
        }
        filtro.doFilter(req, new MockHttpServletResponse(), new MockFilterChain());
        return SecurityContextHolder.getContext().getAuthentication();
    }

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void tokenValidoProduceUsuarioConIdYRol() throws Exception {
        Authentication auth = autenticar(token("cliente1", "ROLE_CLIENT", 7, SECRETO), null);

        UsuarioToken u = (UsuarioToken) auth.getPrincipal();
        assertEquals(7, u.id());
        assertEquals("cliente1", u.username());
        assertTrue(u.tieneRol(Roles.CLIENT));
        assertFalse(SecurityUtils.esInterno());
    }

    @Test
    void tokenFirmadoConOtraClaveEsIgnorado() throws Exception {
        assertNull(autenticar(token("admin", "ROLE_ADMIN", 1, SECRETO + "-otra"), null));
    }

    @Test
    void claveInternaAgregaRolInternoSoloSiEsCorrecta() throws Exception {
        autenticar(token("cliente1", "ROLE_CLIENT", 7, SECRETO), "clave-interna");
        assertTrue(SecurityUtils.esInterno());

        SecurityContextHolder.clearContext();
        autenticar(token("cliente1", "ROLE_CLIENT", 7, SECRETO), "clave-falsa");
        assertFalse(SecurityUtils.esInterno());
    }

    @Test
    void tareaProgramadaSinTokenSeAutenticaComoSistema() throws Exception {
        Authentication auth = autenticar(null, "clave-interna");
        assertEquals(UsuarioToken.SISTEMA, auth.getPrincipal());
        assertTrue(SecurityUtils.esInterno());
    }

    @Test
    void clienteSoloAccedeASusPropiosRecursos() throws Exception {
        autenticar(token("cliente1", "ROLE_CLIENT", 7, SECRETO), null);
        assertDoesNotThrow(() -> SecurityUtils.verificarPropietario(7));
        assertThrows(AccessDeniedException.class, () -> SecurityUtils.verificarPropietario(8));
    }

    @Test
    void personalAccedeARecursosDeCualquierCliente() throws Exception {
        autenticar(token("cajero1", "ROLE_CASHIER", 2, SECRETO), null);
        assertDoesNotThrow(() -> SecurityUtils.verificarPropietario(8));
    }

    @Test
    void rechazaSecretosCortos() {
        assertThrows(IllegalStateException.class, () -> new JwtValidator("corta"));
    }
}
