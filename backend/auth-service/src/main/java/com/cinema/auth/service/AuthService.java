package com.cinema.auth.service;

import com.cinema.auth.kafka.AuditEventPublisher;
import com.cinema.auth.model.PasswordResetToken;
import com.cinema.auth.model.RevokedToken;
import com.cinema.auth.model.User;
import com.cinema.auth.repository.PasswordResetTokenRepository;
import com.cinema.auth.repository.RevokedTokenRepository;
import com.cinema.auth.repository.UserRepository;
import com.cinema.auth.security.JwtUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.ZoneId;

@Service
public class AuthService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private BCryptPasswordEncoder passwordEncoder;

    @Autowired
    private RevokedTokenRepository revokedTokenRepository;

    @Autowired
    private PasswordResetTokenRepository passwordResetTokenRepository;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private EmailService emailService;

    @Autowired
    private AuditEventPublisher auditEventPublisher;

    @Value("${app.password-reset.expiration-minutes}")
    private long resetExpirationMinutes;

    private static final SecureRandom RANDOM = new SecureRandom();

    public User register(String username, String password, String email, String role) {
        if (userRepository.existsByUsername(username)) {
            throw new RuntimeException("El usuario ya existe: " + username);
        }
        if (userRepository.existsByEmail(email)) {
            throw new RuntimeException("El email ya está registrado: " + email);
        }

        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(password)); // BCrypt
        user.setEmail(email);
        user.setRole(role);
        user.setEnabled(true);

        User saved = userRepository.save(user);

        auditEventPublisher.publicar("User", String.valueOf(saved.getId()),
                "CREATE", username, "Registro de nuevo usuario con rol " + role);

        return saved;
    }

    // Logout seguro: invalida el token actual antes de su
    // expiración natural, registrándolo como revocado. Cualquier
    // request posterior con este mismo token será rechazado por
    // el JwtAuthenticationFilter, aunque el token siga siendo
    // criptográficamente válido.
    public void logout(String token, String username) {
        if (revokedTokenRepository.existsByToken(token)) {
            return; // ya estaba revocado, idempotente
        }

        RevokedToken revoked = new RevokedToken();
        revoked.setToken(token);
        revoked.setUsername(username);
        revoked.setExpiresAt(
                jwtUtil.extractExpiration(token)
                        .toInstant()
                        .atZone(ZoneId.systemDefault())
                        .toLocalDateTime());

        revokedTokenRepository.save(revoked);

        auditEventPublisher.publicar("RevokedToken", username,
                "CREATE", username, "Logout: token revocado antes de su expiración");
    }

    // Paso 1 de recuperación: genera un código de 6 dígitos,
    // lo guarda con vigencia corta, y lo envía por email.
    // Por seguridad, no revela si el email existe o no en el
    // mensaje de respuesta (evita enumeración de usuarios).
    public void forgotPassword(String email) {
        User user = userRepository.findByEmail(email).orElse(null);

        if (user == null) {
            return; // silenciosamente no hace nada
        }

        String code = generarCodigo();

        PasswordResetToken resetToken = new PasswordResetToken();
        resetToken.setToken(code);
        resetToken.setUsername(user.getUsername());
        resetToken.setExpiresAt(LocalDateTime.now().plusMinutes(resetExpirationMinutes));
        resetToken.setUsed(false);

        passwordResetTokenRepository.save(resetToken);

        emailService.sendPasswordResetEmail(
                user.getEmail(), user.getUsername(), code);
    }

    // Paso 2 de recuperación: valida el código y, si es correcto
    // y sigue vigente, actualiza la contraseña con BCrypt.
    public void resetPassword(String code, String newPassword) {
        PasswordResetToken resetToken = passwordResetTokenRepository
                .findByToken(code)
                .orElseThrow(() -> new RuntimeException(
                        "Código de recuperación inválido"));

        if (resetToken.isUsed()) {
            throw new RuntimeException(
                    "Este código ya fue utilizado");
        }

        if (resetToken.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new RuntimeException(
                    "El código de recuperación expiró, solicita uno nuevo");
        }

        User user = userRepository.findByUsername(resetToken.getUsername())
                .orElseThrow(() -> new RuntimeException("Usuario no encontrado"));

        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        resetToken.setUsed(true);
        passwordResetTokenRepository.save(resetToken);

        auditEventPublisher.publicar("User", String.valueOf(user.getId()),
                "UPDATE", user.getUsername(),
                "Contraseña restablecida vía recuperación por email");
    }

    private String generarCodigo() {
        // Código numérico de 6 dígitos, fácil de escribir desde
        // el correo, suficientemente difícil de adivinar dado el
        // límite de tiempo corto de vigencia
        int codigo = 100000 + RANDOM.nextInt(900000);
        return String.valueOf(codigo);
    }
}
