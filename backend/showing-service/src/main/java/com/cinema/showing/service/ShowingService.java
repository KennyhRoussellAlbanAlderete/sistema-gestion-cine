package com.cinema.showing.service;

import com.cinema.showing.kafka.AuditEventPublisher;
import com.cinema.showing.kafka.FuncionCanceladaPublisher;
import com.cinema.showing.model.Showing;
import com.cinema.showing.repository.ShowingRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.cinema.common.web.Errores;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Service
public class ShowingService {

    @Autowired
    private ShowingRepository showingRepository;

    @Autowired
    private AuditEventPublisher auditEventPublisher;

    @Autowired
    private FuncionCanceladaPublisher funcionCanceladaPublisher;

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
                .orElseThrow(() -> new Errores.NoEncontrado("Función no encontrada con ID: " + id));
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

    @Transactional
    public Showing createShowing(Showing showing) {
        validarHorario(showing);
        if (showingRepository.existsByRoomAndShowDateAndShowTimeAndStatusNot(
                showing.getRoom(), showing.getShowDate(), showing.getShowTime(), "CANCELLED")) {
            throw new Errores.Conflicto("Ya existe una función en la sala " + showing.getRoom()
                    + " el " + showing.getShowDate() + " a las " + showing.getShowTime());
        }
        showing.setId(null);
        showing.setAvailableSeats(showing.getCapacity()); // una función nueva empieza con la sala libre
        Showing saved = showingRepository.save(showing);
        auditEventPublisher.publicar("Showing", String.valueOf(saved.getId()),
                "CREATE", currentUsername(),
                "Función creada: " + saved.getMovieTitle() + " - " + saved.getRoom());
        return saved;
    }

    @Transactional
    public Showing updateShowing(Integer id, Showing data) {
        Showing showing = getShowingById(id);
        if ("CANCELLED".equals(data.getStatus()) && !"CANCELLED".equals(showing.getStatus())) {
            return cancelarFuncion(id);
        }
        validarHorario(data);
        if (showingRepository.existsByRoomAndShowDateAndShowTimeAndStatusNotAndIdNot(
                data.getRoom(), data.getShowDate(), data.getShowTime(), "CANCELLED", id)) {
            throw new Errores.Conflicto("Ya existe otra función en esa sala, fecha y hora");
        }
        int vendidos = showing.getCapacity() - showing.getAvailableSeats();
        if (data.getCapacity() < vendidos) {
            throw new Errores.ReglaNegocio("La capacidad no puede ser menor a los " + vendidos + " asientos ya vendidos");
        }
        if (vendidos > 0) {
            // Los boletos guardan película, sala, fecha y hora; cambiarlas dejaría boletos
            // con datos falsos y el portero validaría contra una fecha que ya no es la real.
            boolean cambiaProgramacion = !Objects.equals(showing.getMovieId(), data.getMovieId())
                    || !Objects.equals(showing.getRoom(), data.getRoom())
                    || !Objects.equals(showing.getShowDate(), data.getShowDate())
                    || !Objects.equals(showing.getShowTime(), data.getShowTime());
            if (cambiaProgramacion) {
                throw new Errores.ReglaNegocio("La función ya tiene " + vendidos
                        + " boleto(s) vendido(s): no se puede cambiar película, sala, fecha ni hora");
            }
        }
        showing.setMovieId(data.getMovieId());
        showing.setMovieTitle(data.getMovieTitle());
        showing.setRoom(data.getRoom());
        showing.setShowDate(data.getShowDate());
        showing.setShowTime(data.getShowTime());
        showing.setCapacity(data.getCapacity());
        // Los asientos disponibles se recalculan: no se aceptan desde el formulario.
        showing.setAvailableSeats(data.getCapacity() - vendidos);
        showing.setPrice(data.getPrice());
        showing.setStatus(data.getStatus());
        Showing saved = showingRepository.save(showing);
        auditEventPublisher.publicar("Showing", String.valueOf(saved.getId()),
                "UPDATE", currentUsername(),
                "Función actualizada: " + saved.getMovieTitle());
        return saved;
    }

    /**
     * Cancela la función: deja de venderse y se publica el evento "funcion-cancelada" para que
     * sale-service anule sus ventas y reservas (con reembolso) sin que nadie lo haga a mano.
     */
    @Transactional
    public Showing cancelarFuncion(Integer id) {
        Showing showing = getShowingById(id);
        if ("CANCELLED".equals(showing.getStatus())) {
            return showing;
        }
        if ("FINISHED".equals(showing.getStatus())) {
            throw new Errores.ReglaNegocio("La función ya terminó; no se puede cancelar");
        }
        showing.setStatus("CANCELLED");
        Showing saved = showingRepository.save(showing);
        funcionCanceladaPublisher.publicar(saved);
        int vendidos = saved.getCapacity() - saved.getAvailableSeats();
        auditEventPublisher.publicar("Showing", String.valueOf(id), "UPDATE", currentUsername(),
                "Función cancelada: " + saved.getMovieTitle() + " - " + saved.getRoom()
                        + " (" + vendidos + " boleto(s) a anular)");
        return saved;
    }

    private static void validarHorario(Showing s) {
        if ("SCHEDULED".equals(s.getStatus()) && s.getShowDate() != null && s.getShowTime() != null
                && LocalDateTime.of(s.getShowDate(), s.getShowTime()).isBefore(LocalDateTime.now())) {
            throw new Errores.ReglaNegocio("No se puede programar una función en una fecha u hora pasada");
        }
    }

    public void deleteShowing(Integer id) {
        Showing showing = getShowingById(id);
        int vendidos = showing.getCapacity() - showing.getAvailableSeats();
        if (vendidos > 0) {
            throw new Errores.Conflicto("La función tiene " + vendidos
                    + " boleto(s) vendido(s); no se puede eliminar");
        }
        showingRepository.delete(showing);
        auditEventPublisher.publicar("Showing", String.valueOf(id),
                "DELETE", currentUsername(),
                "Función eliminada: " + showing.getMovieTitle());
    }

    // Llamado por ticket-service al reservar un asiento
    // (no se audita individualmente para evitar saturar el log
    // de auditoría con un evento por cada asiento vendido)
    /**
     * Reserva un asiento. Solo para funciones programadas que aún no empiezan;
     * el descuento es atómico en la base de datos.
     */
    @Transactional
    public Showing reserveSeat(Integer id) {
        Showing showing = getShowingById(id);
        if (!"SCHEDULED".equals(showing.getStatus())) {
            throw new Errores.Conflicto("La función no está disponible para la venta");
        }
        if (!LocalDateTime.of(showing.getShowDate(), showing.getShowTime()).isAfter(LocalDateTime.now())) {
            throw new Errores.Conflicto("La función ya comenzó");
        }
        if (showingRepository.reservarAsiento(id) == 0) {
            throw new Errores.Conflicto("No hay asientos disponibles para esta función");
        }
        return getShowingById(id);
    }

    @Transactional
    public Showing releaseSeat(Integer id) {
        getShowingById(id);
        showingRepository.liberarAsiento(id);
        return getShowingById(id);
    }
}
