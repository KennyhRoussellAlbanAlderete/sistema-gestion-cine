package com.cinema.auth.controller;

import com.cinema.auth.model.User;
import com.cinema.auth.repository.UserRepository;
import com.cinema.auth.security.JwtUtil;
import com.cinema.auth.service.AuthService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final JwtUtil jwtUtil;
    private final AuthService authService;
    private final UserRepository userRepository;

    public AuthController(AuthenticationManager authenticationManager, JwtUtil jwtUtil, AuthService authService,
                          UserRepository userRepository) {
        this.authenticationManager = authenticationManager;
        this.jwtUtil = jwtUtil;
        this.authService = authService;
        this.userRepository = userRepository;
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword()));

        UserDetails userDetails = (UserDetails) authentication.getPrincipal();
        String role = userDetails.getAuthorities().iterator().next().getAuthority();
        User user = userRepository.findByUsername(userDetails.getUsername()).orElseThrow();
        String token = jwtUtil.generateToken(user.getUsername(), role, user.getId());

        return ResponseEntity.ok(Map.of(
                "token", token,
                "username", user.getUsername(),
                "userId", user.getId(),
                "role", role,
                "mensaje", "Login exitoso"));
    }

    /** Público para clientes (siempre CLIENT); un ADMIN autenticado puede indicar otro rol. */
    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest request) {
        User user = authService.register(request.getUsername(), request.getPassword(), request.getEmail(),
                request.getRole());
        return ResponseEntity.ok(Map.of(
                "id", user.getId(),
                "username", user.getUsername(),
                "email", user.getEmail(),
                "role", user.getRole()));
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout(@RequestHeader(value = "Authorization", required = false) String authHeader) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return ResponseEntity.badRequest().body(Map.of("mensaje", "Token no proporcionado"));
        }
        String token = authHeader.substring(7);
        authService.logout(token, jwtUtil.extractUsername(token));
        return ResponseEntity.ok(Map.of("mensaje", "Sesión cerrada correctamente"));
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<?> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        authService.forgotPassword(request.getEmail());
        // Mensaje genérico: no revela si el correo está registrado.
        return ResponseEntity.ok(Map.of("mensaje",
                "Si el correo está registrado, recibirás un código de recuperación"));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<?> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request.getEmail(), request.getCode(), request.getNewPassword());
        return ResponseEntity.ok(Map.of("mensaje", "Contraseña actualizada correctamente"));
    }

    // ─── DTOs ───────────────────────────────────────────────
    @Data
    static class LoginRequest {
        @NotBlank(message = "El usuario es obligatorio")
        private String username;
        @NotBlank(message = "La contraseña es obligatoria")
        private String password;
    }

    @Data
    static class RegisterRequest {
        @NotBlank @Size(min = 3, max = 50)
        @Pattern(regexp = "^[A-Za-z0-9._-]+$", message = "Solo letras, números, punto, guion y guion bajo")
        private String username;
        @NotBlank @Size(min = 6, max = 100)
        private String password;
        @NotBlank @Email(message = "Email no válido")
        private String email;
        /** Opcional: solo se respeta si quien registra es ADMIN. */
        private String role;
    }

    @Data
    static class ForgotPasswordRequest {
        @NotBlank(message = "El email es obligatorio")
        @Email
        private String email;
    }

    @Data
    static class ResetPasswordRequest {
        @NotBlank(message = "El email es obligatorio")
        @Email
        private String email;
        @NotBlank(message = "El código es obligatorio")
        private String code;
        @NotBlank @Size(min = 6, max = 100, message = "La contraseña debe tener al menos 6 caracteres")
        private String newPassword;
    }
}
