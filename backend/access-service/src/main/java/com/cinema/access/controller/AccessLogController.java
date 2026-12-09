package com.cinema.access.controller;

import com.cinema.access.dto.AccessRequestDTO;
import com.cinema.access.dto.AccessResponseDTO;
import com.cinema.access.service.AccessLogService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/access")
@CrossOrigin(origins = "*")
public class AccessLogController {

    @Autowired
    private AccessLogService accessLogService;

    // GET - Todos los registros de acceso
    @GetMapping
    public ResponseEntity<List<AccessResponseDTO>> getAllAccessLogs() {
        return ResponseEntity.ok(accessLogService.getAllAccessLogs());
    }

    // GET - Registro por ID
    @GetMapping("/{id}")
    public ResponseEntity<AccessResponseDTO> getAccessLogById(@PathVariable Integer id) {
        return ResponseEntity.ok(accessLogService.getAccessLogById(id));
    }

    // GET - Historial por boleto
    @GetMapping("/ticket/{ticketId}")
    public ResponseEntity<List<AccessResponseDTO>> getByTicket(
            @PathVariable Integer ticketId) {
        return ResponseEntity.ok(accessLogService.getAccessLogsByTicket(ticketId));
    }

    // GET - Historial por validador (username del portero)
    @GetMapping("/validator/{username}")
    public ResponseEntity<List<AccessResponseDTO>> getByValidator(
            @PathVariable String username) {
        return ResponseEntity.ok(accessLogService.getAccessLogsByValidatedBy(username));
    }

    // GET - Filtrar por estado (GRANTED / DENIED)
    @GetMapping("/status/{status}")
    public ResponseEntity<List<AccessResponseDTO>> getByStatus(
            @PathVariable String status) {
        return ResponseEntity.ok(accessLogService.getAccessLogsByStatus(status));
    }

    // POST - Validar acceso (lógica principal: llama a ticket-service)
    @PostMapping("/validate")
    public ResponseEntity<AccessResponseDTO> validateAccess(
            @Valid @RequestBody AccessRequestDTO request) {
        return ResponseEntity.ok(accessLogService.validateAccess(request));
    }

    // PUT - Actualizar el validador de un registro existente
    @PutMapping("/{id}")
    public ResponseEntity<AccessResponseDTO> updateAccessLog(
            @PathVariable Integer id,
            @RequestBody AccessRequestDTO request) {
        return ResponseEntity.ok(accessLogService.updateAccessLog(id, request));
    }

    // DELETE - Eliminar registro de acceso
    @DeleteMapping("/{id}")
    public ResponseEntity<String> deleteAccessLog(@PathVariable Integer id) {
        accessLogService.deleteAccessLog(id);
        return ResponseEntity.ok("Registro de acceso eliminado correctamente");
    }
}
