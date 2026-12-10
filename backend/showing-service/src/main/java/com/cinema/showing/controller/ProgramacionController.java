package com.cinema.showing.controller;

import com.cinema.showing.model.ProgramacionFuncion;
import com.cinema.showing.service.ProgramacionService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Plantillas de programación automática (solo administradores). */
@RestController
@RequestMapping("/api/showings/programaciones")
public class ProgramacionController {

    private final ProgramacionService programacion;

    public ProgramacionController(ProgramacionService programacion) {
        this.programacion = programacion;
    }

    @GetMapping
    public List<ProgramacionFuncion> listar() {
        return programacion.listar();
    }

    @PostMapping
    public ProgramacionFuncion crear(@Valid @RequestBody ProgramacionFuncion p) {
        return programacion.crear(p);
    }

    @PutMapping("/{id}")
    public ProgramacionFuncion actualizar(@PathVariable Integer id, @Valid @RequestBody ProgramacionFuncion p) {
        return programacion.actualizar(id, p);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Integer id) {
        programacion.eliminar(id);
        return ResponseEntity.noContent().build();
    }

    /** Genera ya las funciones que falten, sin esperar a la tarea de cada hora. */
    @PostMapping("/generar")
    public Map<String, Integer> generar() {
        return Map.of("finalizadas", programacion.finalizarPasadas(), "creadas", programacion.generar());
    }
}
