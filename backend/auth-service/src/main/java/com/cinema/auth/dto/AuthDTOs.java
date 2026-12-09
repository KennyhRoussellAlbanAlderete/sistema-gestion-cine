package com.cinema.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

// ─── LOGIN REQUEST ───────────────────────────────────────────
@Data
class LoginRequestDTO {
    @NotBlank(message = "El usuario es obligatorio")
    private String username;

    @NotBlank(message = "La contraseña es obligatoria")
    @Size(min = 6, message = "La contraseña debe tener al menos 6 caracteres")
    private String password;
}

// ─── LOGIN RESPONSE ──────────────────────────────────────────
@Data
class LoginResponseDTO {
    private String token;
    private String username;
    private String role;
    private String mensaje;

    public LoginResponseDTO(String token, String username, String role, String mensaje) {
        this.token = token;
        this.username = username;
        this.role = role;
        this.mensaje = mensaje;
    }
}

// ─── REGISTER REQUEST ────────────────────────────────────────
@Data
class RegisterRequestDTO {
    @NotBlank(message = "El usuario es obligatorio")
    @Size(min = 3, max = 50)
    private String username;

    @NotBlank(message = "La contraseña es obligatoria")
    @Size(min = 6)
    private String password;

    @NotBlank(message = "El email es obligatorio")
    private String email;

    @NotBlank(message = "El rol es obligatorio")
    private String role;
}

// ─── USER RESPONSE ───────────────────────────────────────────
@Data
class UserResponseDTO {
    private Integer id;
    private String username;
    private String email;
    private String role;
    private Boolean enabled;
}
