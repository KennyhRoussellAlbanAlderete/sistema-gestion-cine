package com.cinema.showing.controller;

import com.cinema.showing.model.Showing;
import com.cinema.showing.service.ShowingService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/showings")
public class ShowingController {

    @Autowired
    private ShowingService showingService;

    // GET - Todas las funciones
    @GetMapping
    public ResponseEntity<List<Showing>> getAllShowings() {
        return ResponseEntity.ok(showingService.getAllShowings());
    }

    // GET - Función por ID
    @GetMapping("/{id}")
    public ResponseEntity<Showing> getShowingById(@PathVariable Integer id) {
        return ResponseEntity.ok(showingService.getShowingById(id));
    }

    // GET - Funciones programadas (activas desde hoy)
    @GetMapping("/scheduled")
    public ResponseEntity<List<Showing>> getScheduledShowings() {
        return ResponseEntity.ok(showingService.getScheduledShowings());
    }

    // GET - Funciones por película
    @GetMapping("/movie/{movieId}")
    public ResponseEntity<List<Showing>> getShowingsByMovie(
            @PathVariable Integer movieId) {
        return ResponseEntity.ok(showingService.getShowingsByMovie(movieId));
    }

    // GET - Funciones por fecha
    @GetMapping("/date/{date}")
    public ResponseEntity<List<Showing>> getShowingsByDate(
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(showingService.getShowingsByDate(date));
    }

    // POST - Crear función
    @PostMapping
    public ResponseEntity<Showing> createShowing(@Valid @RequestBody Showing showing) {
        return ResponseEntity.ok(showingService.createShowing(showing));
    }

    // PUT - Actualizar función
    @PutMapping("/{id}")
    public ResponseEntity<Showing> updateShowing(
            @PathVariable Integer id,
            @Valid @RequestBody Showing showing) {
        return ResponseEntity.ok(showingService.updateShowing(id, showing));
    }

    // PUT - Cancelar función: anula automáticamente sus ventas y reservas
    @PutMapping("/{id}/cancel")
    public ResponseEntity<Showing> cancelShowing(@PathVariable Integer id) {
        return ResponseEntity.ok(showingService.cancelarFuncion(id));
    }

    // DELETE - Eliminar función
    @DeleteMapping("/{id}")
    public ResponseEntity<String> deleteShowing(@PathVariable Integer id) {
        showingService.deleteShowing(id);
        return ResponseEntity.ok("Función eliminada correctamente");
    }

    // PUT - Reservar asiento (usado internamente por ticket-service)
    @PutMapping("/{id}/reserve-seat")
    public ResponseEntity<Showing> reserveSeat(@PathVariable Integer id) {
        return ResponseEntity.ok(showingService.reserveSeat(id));
    }

    // PUT - Liberar asiento (usado si se cancela ticket)
    @PutMapping("/{id}/release-seat")
    public ResponseEntity<Showing> releaseSeat(@PathVariable Integer id) {
        return ResponseEntity.ok(showingService.releaseSeat(id));
    }
}
