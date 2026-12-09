package com.cinema.showing.service;

import com.cinema.showing.kafka.AuditEventPublisher;
import com.cinema.showing.model.Showing;
import com.cinema.showing.repository.ShowingRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import java.time.LocalDate;
import java.util.List;

@Service
public class ShowingService {

    @Autowired
    private ShowingRepository showingRepository;

    @Autowired
    private AuditEventPublisher auditEventPublisher;

    private String currentUsername() {
        try {
            Object principal = SecurityContextHolder.getContext()
                    .getAuthentication().getPrincipal();
            return principal != null ? principal.toString() : "sistema";
        } catch (Exception e) {
            return "sistema";
        }
    }

    public List<Showing> getAllShowings() {
        return showingRepository.findAll();
    }

    public Showing getShowingById(Integer id) {
        return showingRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Función no encontrada con ID: " + id));
    }

    public List<Showing> getScheduledShowings() {
        return showingRepository.findByStatusAndShowDateGreaterThanEqual(
                "SCHEDULED", LocalDate.now());
    }

    public List<Showing> getShowingsByMovie(Integer movieId) {
        return showingRepository.findByMovieId(movieId);
    }

    public List<Showing> getShowingsByDate(LocalDate date) {
        return showingRepository.findByShowDate(date);
    }

    public Showing createShowing(Showing showing) {
        Showing saved = showingRepository.save(showing);
        auditEventPublisher.publicar("Showing", String.valueOf(saved.getId()),
                "CREATE", currentUsername(),
                "Función creada: " + saved.getMovieTitle() + " - " + saved.getRoom());
        return saved;
    }

    public Showing updateShowing(Integer id, Showing data) {
        Showing showing = getShowingById(id);
        showing.setMovieId(data.getMovieId());
        showing.setMovieTitle(data.getMovieTitle());
        showing.setRoom(data.getRoom());
        showing.setShowDate(data.getShowDate());
        showing.setShowTime(data.getShowTime());
        showing.setCapacity(data.getCapacity());
        showing.setAvailableSeats(data.getAvailableSeats());
        showing.setPrice(data.getPrice());
        showing.setStatus(data.getStatus());
        Showing saved = showingRepository.save(showing);
        auditEventPublisher.publicar("Showing", String.valueOf(saved.getId()),
                "UPDATE", currentUsername(),
                "Función actualizada: " + saved.getMovieTitle());
        return saved;
    }

    public void deleteShowing(Integer id) {
        Showing showing = getShowingById(id);
        showingRepository.delete(showing);
        auditEventPublisher.publicar("Showing", String.valueOf(id),
                "DELETE", currentUsername(),
                "Función eliminada: " + showing.getMovieTitle());
    }

    // Llamado por ticket-service al reservar un asiento
    // (no se audita individualmente para evitar saturar el log
    // de auditoría con un evento por cada asiento vendido)
    public Showing reserveSeat(Integer id) {
        Showing showing = getShowingById(id);
        if (showing.getAvailableSeats() <= 0) {
            throw new RuntimeException("No hay asientos disponibles para esta función");
        }
        showing.setAvailableSeats(showing.getAvailableSeats() - 1);
        return showingRepository.save(showing);
    }

    // Llamado si se cancela un ticket
    public Showing releaseSeat(Integer id) {
        Showing showing = getShowingById(id);
        showing.setAvailableSeats(showing.getAvailableSeats() + 1);
        return showingRepository.save(showing);
    }
}
