package com.cinema.auth.controller;

import com.cinema.auth.model.User;
import com.cinema.auth.security.JwtUtil;
import com.cinema.auth.service.AuthService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin(origins = "*")
public class AuthController {

    @Autowired
    private AuthenticationManager authenticationManager;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private AuthService authService;

    // POST - Login
    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.getUsername(), request.getPassword()));

        UserDetails userDetails = (UserDetails) authentication.getPrincipal();
        String role = userDetails.getAuthorities().iterator().next().getAuthority();
        String token = jwtUtil.generateToken(userDetails.getUsername(), role);

        return ResponseEntity.ok(Map.of(
                "token", token,
                "username", userDetails.getUsername(),
                "role", role,
                "mensaje", "Login exitoso"
        ));
    }

    // POST - Registro
    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest request) {
        User user = authService.register(
                request.getUsername(),
                request.getPassword(),
                request.getEmail(),
                request.getRole()
        );
        return ResponseEntity.ok(Map.of(
                "id", user.getId(),
                "username", user.getUsername(),
                "email", user.getEmail(),
                "role", user.getRole()
        ));
    }

    // POST - Logout seguro: revoca el token actual antes de su
    // expiración natural
    @PostMapping("/logout")
    public ResponseEntity<?> logout(
            @RequestHeader("Authorization") String authHeader) {

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return ResponseEntity.badRequest().body(
                    Map.of("mensaje", "Token no proporcionado"));
        }

        String token = authHeader.substring(7);
        String username = jwtUtil.extractUsername(token);

        authService.logout(token, username);

        return ResponseEntity.ok(Map.of(
                "mensaje", "Sesión cerrada correctamente"));
    }

    // POST - Paso 1 de recuperación: solicita el código por email
    @PostMapping("/forgot-password")
    public ResponseEntity<?> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request) {
        authService.forgotPassword(request.getEmail());

        // Mensaje genérico siempre, exista o no el email
        // (evita que alguien pueda enumerar usuarios registrados)
        return ResponseEntity.ok(Map.of("mensaje",
                "Si el correo está registrado, recibirás un código de recuperación"));
    }

    // POST - Paso 2 de recuperación: valida el código y cambia
    // la contraseña
    @PostMapping("/reset-password")
    public ResponseEntity<?> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request.getCode(), request.getNewPassword());

        return ResponseEntity.ok(Map.of("mensaje",
                "Contraseña actualizada correctamente"));
    }

    // ─── DTOs internos ───────────────────────────────────────
    @Data
    static class LoginRequest {
        @NotBlank(message = "El usuario es obligatorio")
        private String username;
        @NotBlank(message = "La contraseña es obligatoria")
        @Size(min = 6)
        private String password;
    }

    @Data
    static class RegisterRequest {
        @NotBlank private String username;
        @NotBlank @Size(min = 6) private String password;
        @NotBlank private String email;
        @NotBlank private String role;
    }

    @Data
    static class ForgotPasswordRequest {
        @NotBlank(message = "El email es obligatorio")
        private String email;
    }

    @Data
    static class ResetPasswordRequest {
        @NotBlank(message = "El código es obligatorio")
        private String code;
        @NotBlank @Size(min = 6, message = "La contraseña debe tener al menos 6 caracteres")
        private String newPassword;
    }
}
