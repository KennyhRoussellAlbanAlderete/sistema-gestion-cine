package com.cinema.audit.controller;

import com.cinema.audit.model.AuditLog;
import com.cinema.audit.repository.AuditLogRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/audit")
@CrossOrigin(origins = "*")
public class AuditLogController {

    @Autowired
    private AuditLogRepository auditLogRepository;

    // GET - Todo el historial, más reciente primero
    @GetMapping
    public ResponseEntity<List<AuditLog>> getAll() {
        return ResponseEntity.ok(auditLogRepository.findAllByOrderByOccurredAtDesc());
    }

    // GET - Filtrar por microservicio de origen
    @GetMapping("/service/{service}")
    public ResponseEntity<List<AuditLog>> getByService(@PathVariable String service) {
        return ResponseEntity.ok(
                auditLogRepository.findByServiceOrderByOccurredAtDesc(service));
    }

    // GET - Filtrar por tipo de entidad (ej. "Sale", "Ticket")
    @GetMapping("/entity/{entity}")
    public ResponseEntity<List<AuditLog>> getByEntity(@PathVariable String entity) {
        return ResponseEntity.ok(
                auditLogRepository.findByEntityOrderByOccurredAtDesc(entity));
    }

    // GET - Filtrar por usuario que realizó la acción
    @GetMapping("/user/{username}")
    public ResponseEntity<List<AuditLog>> getByUser(@PathVariable String username) {
        return ResponseEntity.ok(
                auditLogRepository.findByPerformedByOrderByOccurredAtDesc(username));
    }

    // GET - Filtrar por tipo de acción (CREATE, UPDATE, DELETE)
    @GetMapping("/action/{action}")
    public ResponseEntity<List<AuditLog>> getByAction(@PathVariable String action) {
        return ResponseEntity.ok(
                auditLogRepository.findByActionOrderByOccurredAtDesc(action.toUpperCase()));
    }
}
