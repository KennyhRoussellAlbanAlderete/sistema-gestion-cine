package com.cinema.access.service;

import com.cinema.common.web.Errores;
import com.cinema.access.client.TicketClient;
import com.cinema.access.dto.AccessRequestDTO;
import com.cinema.access.dto.AccessResponseDTO;
import com.cinema.access.kafka.AuditEventPublisher;
import com.cinema.access.model.AccessLog;
import com.cinema.access.repository.AccessLogRepository;
import feign.FeignException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.cinema.common.security.SecurityUtils;
import java.time.LocalDate;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class AccessLogService {

    @Autowired
    private AccessLogRepository accessLogRepository;

    @Autowired
    private TicketClient ticketClient;

    @Autowired
    private AuditEventPublisher auditEventPublisher;

    // ─── Obtener todos los registros ──────────────────────────
    public List<AccessResponseDTO> getAllAccessLogs() {
        return accessLogRepository.findAll()
                .stream().map(this::mapToDTO).collect(Collectors.toList());
    }

    // ─── Obtener por ID ───────────────────────────────────────
    public AccessResponseDTO getAccessLogById(Integer id) {
        AccessLog log = accessLogRepository.findById(id)
                .orElseThrow(() -> new RuntimeException(
                        "Registro de acceso no encontrado con ID: " + id));
        return mapToDTO(log);
    }

    // ─── Historial por boleto ─────────────────────────────────
    public List<AccessResponseDTO> getAccessLogsByTicket(Integer ticketId) {
        return accessLogRepository.findByTicketId(ticketId)
                .stream().map(this::mapToDTO).collect(Collectors.toList());
    }

    // ─── Historial por validador ──────────────────────────────
    public List<AccessResponseDTO> getAccessLogsByValidatedBy(String validatedBy) {
        return accessLogRepository.findByValidatedBy(validatedBy)
                .stream().map(this::mapToDTO).collect(Collectors.toList());
    }

    // ─── Historial por estado ─────────────────────────────────
    public List<AccessResponseDTO> getAccessLogsByStatus(String status) {
        return accessLogRepository.findByStatus(status.toUpperCase())
                .stream().map(this::mapToDTO).collect(Collectors.toList());
    }

    // ─── Validar acceso (lógica principal) ────────────────────
    public AccessResponseDTO validateAccess(AccessRequestDTO request) {

        // 1. Obtener datos del boleto desde ticket-service vía Feign
        Map<String, Object> ticket;
        try {
            ticket = ticketClient.getTicket(request.getTicketId());
        } catch (FeignException.NotFound e) {
            throw new Errores.NoEncontrado(
                    "Boleto no encontrado con ID: " + request.getTicketId());
        } catch (Exception e) {
            throw new RuntimeException(
                    "No se pudo conectar con el servicio de boletos: " + e.getMessage());
        }

        // 2. Construir el registro con los datos del boleto (desnormalización)
        String validador = SecurityUtils.nombreActual(); // el portero autenticado, no el body
        AccessLog log = new AccessLog();
        log.setTicketId(request.getTicketId());
        log.setMovieTitle((String) ticket.get("movieTitle"));
        log.setRoom((String) ticket.get("room"));
        log.setSeat((String) ticket.get("seat"));
        log.setUsername((String) ticket.get("username"));
        log.setValidatedBy(validador);

        String ticketStatus = (String) ticket.get("status");
        String fechaFuncion = String.valueOf(ticket.get("showDate"));
        String hoy = LocalDate.now().toString();

        String motivo = null;
        if ("USED".equals(ticketStatus)) {
            motivo = "El boleto ya fue utilizado anteriormente";
        } else if ("CANCELLED".equals(ticketStatus)) {
            motivo = "El boleto está cancelado";
        } else if ("RESERVED".equals(ticketStatus)) {
            motivo = "El boleto no ha sido pagado";
        } else if (!"ACTIVE".equals(ticketStatus)) {
            motivo = "Estado del boleto inválido: " + ticketStatus;
        } else if (!hoy.equals(fechaFuncion)) {
            motivo = "El boleto es para la función del " + fechaFuncion;
        }

        if (motivo == null) {
            // markAsUsed solo procede si el boleto sigue ACTIVE: dos validaciones simultáneas
            // del mismo boleto no pueden conceder dos accesos.
            try {
                ticketClient.markAsUsed(request.getTicketId());
                log.setStatus("GRANTED");
                log.setDenialReason(null);
            } catch (FeignException.Conflict e) {
                log.setStatus("DENIED");
                log.setDenialReason("El boleto ya fue utilizado anteriormente");
            }
        } else {
            log.setStatus("DENIED");
            log.setDenialReason(motivo);
        }

        AccessLog saved = accessLogRepository.save(log);

        auditEventPublisher.publicar("AccessLog", String.valueOf(saved.getId()),
                "CREATE", validador,
                "Validación de boleto " + request.getTicketId()
                        + " -> " + saved.getStatus());

        return mapToDTO(saved);
    }
    public AccessResponseDTO updateAccessLog(Integer id, AccessRequestDTO request) {
        AccessLog log = accessLogRepository.findById(id)
                .orElseThrow(() -> new RuntimeException(
                        "Registro de acceso no encontrado con ID: " + id));

        if (request.getValidatedBy() != null && !request.getValidatedBy().isBlank()) {
            log.setValidatedBy(request.getValidatedBy());
        }

        return mapToDTO(accessLogRepository.save(log));
    }

    // ─── Eliminar registro ────────────────────────────────────
    public void deleteAccessLog(Integer id) {
        AccessLog log = accessLogRepository.findById(id)
                .orElseThrow(() -> new RuntimeException(
                        "Registro de acceso no encontrado con ID: " + id));
        accessLogRepository.delete(log);

        auditEventPublisher.publicar("AccessLog", String.valueOf(id),
                "DELETE", log.getValidatedBy(),
                "Registro de acceso eliminado para boleto " + log.getTicketId());
    }

    // ─── Mapper entidad → DTO ─────────────────────────────────
    private AccessResponseDTO mapToDTO(AccessLog log) {
        AccessResponseDTO dto = new AccessResponseDTO();
        dto.setId(log.getId());
        dto.setTicketId(log.getTicketId());
        dto.setMovieTitle(log.getMovieTitle());
        dto.setRoom(log.getRoom());
        dto.setSeat(log.getSeat());
        dto.setUsername(log.getUsername());
        dto.setValidatedBy(log.getValidatedBy());
        dto.setValidatedAt(log.getValidatedAt());
        dto.setStatus(log.getStatus());
        dto.setDenialReason(log.getDenialReason());
        return dto;
    }
}
