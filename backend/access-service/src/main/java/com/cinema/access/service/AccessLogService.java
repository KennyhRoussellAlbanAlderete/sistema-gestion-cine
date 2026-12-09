package com.cinema.access.service;

import com.cinema.access.client.TicketClient;
import com.cinema.access.dto.AccessRequestDTO;
import com.cinema.access.dto.AccessResponseDTO;
import com.cinema.access.kafka.AuditEventPublisher;
import com.cinema.access.model.AccessLog;
import com.cinema.access.repository.AccessLogRepository;
import feign.FeignException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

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
            throw new RuntimeException(
                    "Boleto no encontrado con ID: " + request.getTicketId());
        } catch (Exception e) {
            throw new RuntimeException(
                    "No se pudo conectar con el servicio de boletos: " + e.getMessage());
        }

        // 2. Construir el registro con los datos del boleto (desnormalización)
        AccessLog log = new AccessLog();
        log.setTicketId(request.getTicketId());
        log.setMovieTitle((String) ticket.get("movieTitle"));
        log.setRoom((String) ticket.get("room"));
        log.setSeat((String) ticket.get("seat"));
        log.setUsername((String) ticket.get("username"));
        log.setValidatedBy(request.getValidatedBy());

        // 3. Verificar estado del boleto
        String ticketStatus = (String) ticket.get("status");

        if ("ACTIVE".equals(ticketStatus)) {
            // Acceso concedido: marcar boleto como USED en ticket-service
            log.setStatus("GRANTED");
            log.setDenialReason(null);

            try {
                ticketClient.markAsUsed(request.getTicketId());
            } catch (Exception e) {
                throw new RuntimeException(
                        "Error al marcar el boleto como usado: " + e.getMessage());
            }

        } else if ("USED".equals(ticketStatus)) {
            log.setStatus("DENIED");
            log.setDenialReason("El boleto ya fue utilizado anteriormente");

        } else if ("CANCELLED".equals(ticketStatus)) {
            log.setStatus("DENIED");
            log.setDenialReason("El boleto está cancelado");

        } else {
            log.setStatus("DENIED");
            log.setDenialReason("Estado del boleto inválido: " + ticketStatus);
        }

        AccessLog saved = accessLogRepository.save(log);

        auditEventPublisher.publicar("AccessLog", String.valueOf(saved.getId()),
                "CREATE", request.getValidatedBy(),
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
