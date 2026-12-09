package com.cinema.auth.controller;

import com.cinema.auth.kafka.AuditEventPublisher;
import com.cinema.auth.model.User;
import com.cinema.auth.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/auth/users")
@CrossOrigin(origins = "*")
public class UserController {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private BCryptPasswordEncoder passwordEncoder;

    @Autowired
    private AuditEventPublisher auditEventPublisher;

    private String currentUsername() {
        Object principal = SecurityContextHolder.getContext()
                .getAuthentication().getPrincipal();
        if (principal instanceof org.springframework.security.core.userdetails.UserDetails ud) {
            return ud.getUsername();
        }
        return principal != null ? principal.toString() : "desconocido";
    }

    // GET - Todos los usuarios
    @GetMapping
    public ResponseEntity<List<User>> getAllUsers() {
        List<User> users = userRepository.findAll();
        // No devolver passwords
        users.forEach(u -> u.setPassword(null));
        return ResponseEntity.ok(users);
    }

    // GET - Usuario por ID
    @GetMapping("/{id}")
    public ResponseEntity<User> getUserById(@PathVariable Integer id) {
        return userRepository.findById(id)
                .map(u -> { u.setPassword(null); return ResponseEntity.ok(u); })
                .orElseThrow(() -> new RuntimeException(
                        "Usuario no encontrado: " + id));
    }

    // GET - Usuario por username
    @GetMapping("/by-username/{username}")
    public ResponseEntity<User> getUserByUsername(
            @PathVariable String username) {
        return userRepository.findByUsername(username)
                .map(u -> { u.setPassword(null); return ResponseEntity.ok(u); })
                .orElseThrow(() -> new RuntimeException(
                        "Usuario no encontrado: " + username));
    }

    // PUT - Actualizar usuario
    @PutMapping("/{id}")
    public ResponseEntity<User> updateUser(
            @PathVariable Integer id,
            @RequestBody Map<String, String> body) {

        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException(
                        "Usuario no encontrado: " + id));

        StringBuilder cambios = new StringBuilder();

        if (body.containsKey("email")) {
            cambios.append("email -> ").append(body.get("email")).append("; ");
            user.setEmail(body.get("email"));
        }
        if (body.containsKey("role")) {
            cambios.append("role -> ").append(body.get("role")).append("; ");
            user.setRole(body.get("role"));
        }
        if (body.containsKey("password") &&
                !body.get("password").isEmpty()) {
            cambios.append("password actualizada; ");
            user.setPassword(passwordEncoder.encode(body.get("password")));
        }

        User saved = userRepository.save(user);
        saved.setPassword(null);

        auditEventPublisher.publicar("User", String.valueOf(saved.getId()),
                "UPDATE", currentUsername(), cambios.toString());

        return ResponseEntity.ok(saved);
    }

    // DELETE - Eliminar usuario
    @DeleteMapping("/{id}")
    public ResponseEntity<String> deleteUser(@PathVariable Integer id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException(
                        "Usuario no encontrado: " + id));
        userRepository.delete(user);

        auditEventPublisher.publicar("User", String.valueOf(id),
                "DELETE", currentUsername(),
                "Usuario eliminado: " + user.getUsername());

        return ResponseEntity.ok("Usuario eliminado correctamente");
    }
}
