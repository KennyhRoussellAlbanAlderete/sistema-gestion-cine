package com.cinema.auth.service;

import com.cinema.auth.kafka.AuditEventPublisher;
import com.cinema.auth.kafka.TokenRevocadoPublisher;
import com.cinema.auth.model.PasswordResetToken;
import com.cinema.auth.model.RevokedToken;
import com.cinema.auth.model.User;
import com.cinema.auth.repository.PasswordResetTokenRepository;
import com.cinema.auth.repository.RevokedTokenRepository;
import com.cinema.auth.repository.UserRepository;
import com.cinema.auth.security.JwtUtil;
import com.cinema.auth.security.TokenHash;
import com.cinema.common.security.Roles;
import com.cinema.common.security.SecurityUtils;
import com.cinema.common.web.Errores;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.Locale;
import java.util.Set;

@Service
public class AuthService {

    static final Set<String> ROLES_VALIDOS = Set.of(Roles.ADMIN, Roles.CASHIER, Roles.DOORMAN, Roles.CLIENT);
    static final int MAX_INTENTOS_CODIGO = 5;
    static final long SEGUNDOS_ENTRE_CODIGOS = 60;

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final BCryptPasswordEncoder passwordEncoder;
    private final RevokedTokenRepository revokedTokenRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final JwtUtil jwtUtil;
    private final EmailService emailService;
    private final AuditEventPublisher auditEventPublisher;
    private final TokenRevocadoPublisher tokenRevocadoPublisher;
    private final long resetExpirationMinutes;

    public AuthService(UserRepository userRepository, BCryptPasswordEncoder passwordEncoder,
                       RevokedTokenRepository revokedTokenRepository,
                       PasswordResetTokenRepository passwordResetTokenRepository, JwtUtil jwtUtil,
                       EmailService emailService, AuditEventPublisher auditEventPublisher,
                       TokenRevocadoPublisher tokenRevocadoPublisher,
                       @Value("${app.password-reset.expiration-minutes}") long resetExpirationMinutes) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.revokedTokenRepository = revokedTokenRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.jwtUtil = jwtUtil;
        this.emailService = emailService;
        this.auditEventPublisher = auditEventPublisher;
        this.tokenRevocadoPublisher = tokenRevocadoPublisher;
        this.resetExpirationMinutes = resetExpirationMinutes;
    }

    /**
     * Registro de usuarios. El rol lo decide el servidor: quien se registra solo puede
     * ser CLIENT; únicamente un ADMIN autenticado puede crear cajeros, porteros o admins.
     */
    @Transactional
    public User register(String username, String password, String email, String rolSolicitado) {
        String rol = Roles.CLIENT;
        if (SecurityUtils.tieneAlgunRol(Roles.ADMIN) && rolSolicitado != null && !rolSolicitado.isBlank()) {
            rol = normalizarRol(rolSolicitado);
        }
        if (userRepository.existsByUsername(username)) {
            throw new Errores.Conflicto("El usuario ya existe: " + username);
        }
        if (userRepository.existsByEmail(email)) {
            throw new Errores.Conflicto("El email ya está registrado");
        }

        User user = new User();
        user.setUsername(username.trim());
        user.setPassword(passwordEncoder.encode(password));
        user.setEmail(email.trim().toLowerCase(Locale.ROOT));
        user.setRole(rol);
        user.setEnabled(true);
        User saved = userRepository.save(user);

        auditEventPublisher.publicar("User", String.valueOf(saved.getId()), "CREATE",
                SecurityUtils.tieneAlgunRol(Roles.ADMIN) ? SecurityUtils.nombreActual() : username,
                "Registro de usuario con rol " + rol);
        return saved;
    }

    /** Acepta "CASHIER" o "ROLE_CASHIER" y rechaza roles desconocidos. */
    public static String normalizarRol(String rol) {
        String r = rol.trim().toUpperCase(Locale.ROOT).replaceFirst("^" + Roles.PREFIJO, "");
        if (!ROLES_VALIDOS.contains(r)) {
            throw new Errores.ReglaNegocio("Rol no válido: " + rol);
        }
        return r;
    }

    /**
     * Logout: guarda el hash del token como revocado y lo publica en Kafka para que
     * el API Gateway lo rechace también en los demás microservicios.
     */
    @Transactional
    public void logout(String token, String username) {
        String hash = TokenHash.sha256(token);
        if (revokedTokenRepository.existsByToken(hash)) {
            return;
        }
        Date expira = jwtUtil.extractExpiration(token);
        RevokedToken revoked = new RevokedToken();
        revoked.setToken(hash);
        revoked.setUsername(username);
        revoked.setExpiresAt(expira.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime());
        revokedTokenRepository.save(revoked);

        tokenRevocadoPublisher.publicar(hash, expira.getTime());
        auditEventPublisher.publicar("RevokedToken", username, "CREATE", username,
                "Logout: token revocado antes de su expiración");
    }

    /**
     * Paso 1 de recuperación. No revela si el email existe y limita la emisión
     * a un código por minuto por usuario.
     */
    @Transactional
    public void forgotPassword(String email) {
        User user = userRepository.findByEmail(email.trim().toLowerCase(Locale.ROOT)).orElse(null);
        if (user == null) {
            return;
        }
        var ultimo = passwordResetTokenRepository.findFirstByUsernameAndUsedFalseOrderByCreatedAtDesc(user.getUsername());
        if (ultimo.isPresent() && ultimo.get().getCreatedAt().isAfter(LocalDateTime.now().minusSeconds(SEGUNDOS_ENTRE_CODIGOS))) {
            return;
        }
        ultimo.ifPresent(t -> {
            t.setUsed(true); // solo queda vigente el código más reciente
            passwordResetTokenRepository.save(t);
        });

        String codigo = generarCodigo();
        for (int i = 0; i < 5 && passwordResetTokenRepository.existsByToken(hashCodigo(user.getUsername(), codigo)); i++) {
            codigo = generarCodigo(); // evita chocar con un código antiguo del mismo usuario
        }
        PasswordResetToken resetToken = new PasswordResetToken();
        resetToken.setToken(hashCodigo(user.getUsername(), codigo));
        resetToken.setUsername(user.getUsername());
        resetToken.setExpiresAt(LocalDateTime.now().plusMinutes(resetExpirationMinutes));
        resetToken.setUsed(false);
        passwordResetTokenRepository.save(resetToken);

        try {
            emailService.sendPasswordResetEmail(user.getEmail(), user.getUsername(), codigo);
        } catch (Exception e) {
            log.error("No se pudo enviar el correo de recuperación (¿MAIL_USERNAME/MAIL_PASSWORD configurados?)", e);
        }
    }

    /**
     * Paso 2. El código se valida contra el email que lo solicitó y se invalida tras
     * {@value #MAX_INTENTOS_CODIGO} intentos fallidos.
     */
    @Transactional(noRollbackFor = Errores.ReglaNegocio.class)
    public void resetPassword(String email, String code, String newPassword) {
        final String invalido = "Código inválido o expirado";
        User user = userRepository.findByEmail(email.trim().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new Errores.ReglaNegocio(invalido));
        PasswordResetToken token = passwordResetTokenRepository
                .findFirstByUsernameAndUsedFalseOrderByCreatedAtDesc(user.getUsername())
                .filter(t -> t.getExpiresAt().isAfter(LocalDateTime.now()))
                .orElseThrow(() -> new Errores.ReglaNegocio(invalido));

        boolean coincide = MessageDigest.isEqual(
                token.getToken().getBytes(StandardCharsets.UTF_8),
                hashCodigo(user.getUsername(), code.trim()).getBytes(StandardCharsets.UTF_8));
        if (!coincide) {
            token.setIntentos(token.getIntentos() + 1);
            if (token.getIntentos() >= MAX_INTENTOS_CODIGO) {
                token.setUsed(true);
            }
            passwordResetTokenRepository.save(token);
            throw new Errores.ReglaNegocio(invalido);
        }

        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        token.setUsed(true);
        passwordResetTokenRepository.save(token);

        auditEventPublisher.publicar("User", String.valueOf(user.getId()), "UPDATE", user.getUsername(),
                "Contraseña restablecida vía recuperación por email");
    }

    static String hashCodigo(String username, String codigo) {
        return TokenHash.sha256(username + ":" + codigo);
    }

    private String generarCodigo() {
        return String.valueOf(100000 + RANDOM.nextInt(900000));
    }
}
