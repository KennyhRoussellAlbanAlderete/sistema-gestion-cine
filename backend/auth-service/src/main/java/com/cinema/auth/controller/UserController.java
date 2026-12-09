package com.cinema.auth.controller;

import com.cinema.auth.kafka.AuditEventPublisher;
import com.cinema.auth.model.User;
import com.cinema.auth.repository.UserRepository;
import com.cinema.auth.service.AuthService;
import com.cinema.common.security.Roles;
import com.cinema.common.security.SecurityUtils;
import com.cinema.common.security.UsuarioToken;
import com.cinema.common.web.Errores;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Gestión de usuarios. Admin: todo. Cajero: listar (para elegir al cliente en boletería).
 * Cualquier usuario: ver y actualizar su propio email o contraseña, nunca su rol.
 */
@RestController
@RequestMapping("/api/auth/users")
public class UserController {

    /** Vista pública del usuario: nunca incluye la contraseña. */
    public record UserDTO(Integer id, String username, String email, String role, Boolean enabled) {
        static UserDTO from(User u) {
            return new UserDTO(u.getId(), u.getUsername(), u.getEmail(), u.getRole(), u.getEnabled());
        }
    }

    private final UserRepository userRepository;
    private final BCryptPasswordEncoder passwordEncoder;
    private final AuditEventPublisher auditEventPublisher;

    public UserController(UserRepository userRepository, BCryptPasswordEncoder passwordEncoder,
                          AuditEventPublisher auditEventPublisher) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditEventPublisher = auditEventPublisher;
    }

    private static void verificarAdminOPropio(Integer id) {
        UsuarioToken actual = SecurityUtils.usuarioActual();
        if (!actual.tieneRol(Roles.ADMIN) && !Objects.equals(actual.id(), id)) {
            throw new AccessDeniedException("Solo puede consultar o modificar su propio usuario");
        }
    }

    private User buscar(Integer id) {
        return userRepository.findById(id).orElseThrow(() -> new Errores.NoEncontrado("Usuario no encontrado: " + id));
    }

    @GetMapping
    public List<UserDTO> getAllUsers() {
        return userRepository.findAll().stream().map(UserDTO::from).toList();
    }

    @GetMapping("/{id}")
    public UserDTO getUserById(@PathVariable Integer id) {
        verificarAdminOPropio(id);
        return UserDTO.from(buscar(id));
    }

    @GetMapping("/by-username/{username}")
    public UserDTO getUserByUsername(@PathVariable String username) {
        User u = userRepository.findByUsername(username)
                .orElseThrow(() -> new Errores.NoEncontrado("Usuario no encontrado: " + username));
        verificarAdminOPropio(u.getId());
        return UserDTO.from(u);
    }

    @PutMapping("/{id}")
    @Transactional
    public UserDTO updateUser(@PathVariable Integer id, @RequestBody Map<String, String> body) {
        verificarAdminOPropio(id);
        boolean esAdmin = SecurityUtils.tieneAlgunRol(Roles.ADMIN);
        User user = buscar(id);
        StringBuilder cambios = new StringBuilder();

        String email = body.get("email");
        if (email != null && !email.isBlank() && !email.equalsIgnoreCase(user.getEmail())) {
            if (!email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
                throw new Errores.ReglaNegocio("Email no válido");
            }
            if (userRepository.existsByEmail(email)) {
                throw new Errores.Conflicto("El email ya está registrado");
            }
            user.setEmail(email.trim().toLowerCase());
            cambios.append("email actualizado; ");
        }
        String role = body.get("role");
        if (role != null && !role.isBlank()) {
            String nuevo = AuthService.normalizarRol(role);
            if (!nuevo.equals(user.getRole())) {
                if (!esAdmin) {
                    throw new AccessDeniedException("Solo un administrador puede cambiar roles");
                }
                cambios.append("role -> ").append(nuevo).append("; ");
                user.setRole(nuevo);
            }
        }
        String password = body.get("password");
        if (password != null && !password.isEmpty()) {
            if (password.length() < 6) {
                throw new Errores.ReglaNegocio("La contraseña debe tener al menos 6 caracteres");
            }
            user.setPassword(passwordEncoder.encode(password));
            cambios.append("password actualizada; ");
        }

        User saved = userRepository.save(user);
        auditEventPublisher.publicar("User", String.valueOf(saved.getId()), "UPDATE",
                SecurityUtils.nombreActual(), cambios.toString());
        return UserDTO.from(saved);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<String> deleteUser(@PathVariable Integer id) {
        if (Objects.equals(SecurityUtils.usuarioActual().id(), id)) {
            throw new Errores.ReglaNegocio("No puede eliminar su propio usuario");
        }
        User user = buscar(id);
        userRepository.delete(user);
        auditEventPublisher.publicar("User", String.valueOf(id), "DELETE", SecurityUtils.nombreActual(),
                "Usuario eliminado: " + user.getUsername());
        return ResponseEntity.ok("Usuario eliminado correctamente");
    }
}
