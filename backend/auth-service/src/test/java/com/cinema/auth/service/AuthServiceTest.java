package com.cinema.auth.service;

import com.cinema.auth.kafka.AuditEventPublisher;
import com.cinema.auth.kafka.TokenRevocadoPublisher;
import com.cinema.auth.model.PasswordResetToken;
import com.cinema.auth.model.User;
import com.cinema.auth.repository.PasswordResetTokenRepository;
import com.cinema.auth.repository.RevokedTokenRepository;
import com.cinema.auth.repository.UserRepository;
import com.cinema.auth.security.JwtUtil;
import com.cinema.common.security.SesionDePrueba;
import com.cinema.common.web.Errores;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock UserRepository users;
    @Mock RevokedTokenRepository revoked;
    @Mock PasswordResetTokenRepository resetTokens;
    @Mock JwtUtil jwt;
    @Mock EmailService email;
    @Mock AuditEventPublisher audit;
    @Mock TokenRevocadoPublisher tokenRevocado;
    BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    AuthService service;

    @BeforeEach
    void setUp() {
        service = new AuthService(users, encoder, revoked, resetTokens, jwt, email, audit, tokenRevocado, 15);
    }

    @AfterEach
    void tearDown() {
        SesionDePrueba.limpiar();
    }

    private void guardarDevuelveElUsuario() {
        when(users.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void quienSeRegistraSoloPuedeSerCliente() {
        guardarDevuelveElUsuario();
        User u = service.register("intruso", "secreto123", "a@b.com", "ADMIN");
        assertEquals("CLIENT", u.getRole());
    }

    @Test
    void unAdminPuedeCrearCajeros() {
        SesionDePrueba.como(1, "admin", "ADMIN");
        guardarDevuelveElUsuario();
        User u = service.register("cajero3", "secreto123", "c@b.com", "ROLE_CASHIER");
        assertEquals("CASHIER", u.getRole());
    }

    @Test
    void rolesInventadosSeRechazan() {
        SesionDePrueba.como(1, "admin", "ADMIN");
        assertThrows(Errores.ReglaNegocio.class,
                () -> service.register("x", "secreto123", "x@b.com", "SUPERUSER"));
    }

    @Test
    void usuarioDuplicadoEsConflicto() {
        when(users.existsByUsername("cliente1")).thenReturn(true);
        assertThrows(Errores.Conflicto.class,
                () -> service.register("cliente1", "secreto123", "n@b.com", null));
    }

    private PasswordResetToken codigoVigente(String usuario, String codigo) {
        PasswordResetToken t = new PasswordResetToken();
        t.setUsername(usuario);
        t.setToken(AuthService.hashCodigo(usuario, codigo));
        t.setCreatedAt(LocalDateTime.now());
        t.setExpiresAt(LocalDateTime.now().plusMinutes(15));
        return t;
    }

    private User usuario() {
        User u = new User();
        u.setId(6);
        u.setUsername("cliente1");
        u.setEmail("cliente1@gmail.com");
        u.setPassword("hash");
        return u;
    }

    @Test
    void elCodigoCorrectoCambiaLaContrasena() {
        User u = usuario();
        PasswordResetToken t = codigoVigente("cliente1", "123456");
        when(users.findByEmail("cliente1@gmail.com")).thenReturn(Optional.of(u));
        when(resetTokens.findFirstByUsernameAndUsedFalseOrderByCreatedAtDesc("cliente1")).thenReturn(Optional.of(t));

        service.resetPassword("cliente1@gmail.com", "123456", "nuevaClave1");

        assertTrue(encoder.matches("nuevaClave1", u.getPassword()));
        assertTrue(t.isUsed());
    }

    @Test
    void cincoIntentosFallidosInvalidanElCodigo() {
        PasswordResetToken t = codigoVigente("cliente1", "123456");
        when(users.findByEmail("cliente1@gmail.com")).thenReturn(Optional.of(usuario()));
        // Igual que la consulta real: solo devuelve el código si no está usado.
        when(resetTokens.findFirstByUsernameAndUsedFalseOrderByCreatedAtDesc("cliente1"))
                .thenAnswer(i -> t.isUsed() ? Optional.empty() : Optional.of(t));

        for (int i = 0; i < 5; i++) {
            assertThrows(Errores.ReglaNegocio.class,
                    () -> service.resetPassword("cliente1@gmail.com", "000000", "nuevaClave1"));
        }
        assertTrue(t.isUsed());
        // Ni siquiera el código correcto sirve ya.
        assertThrows(Errores.ReglaNegocio.class,
                () -> service.resetPassword("cliente1@gmail.com", "123456", "nuevaClave1"));
    }

    @Test
    void elCodigoDeUnUsuarioNoSirveParaOtro() {
        PasswordResetToken t = codigoVigente("cliente1", "123456");
        User otro = usuario();
        otro.setUsername("cliente2");
        otro.setEmail("cliente2@gmail.com");
        when(users.findByEmail("cliente2@gmail.com")).thenReturn(Optional.of(otro));
        when(resetTokens.findFirstByUsernameAndUsedFalseOrderByCreatedAtDesc("cliente2")).thenReturn(Optional.empty());

        assertThrows(Errores.ReglaNegocio.class,
                () -> service.resetPassword("cliente2@gmail.com", "123456", "nuevaClave1"));
        assertFalse(t.isUsed());
    }
}
