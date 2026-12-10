package com.cinema.showing.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Mantiene la cartelera al día sin intervención: al arrancar y cada hora genera las funciones
 * de los próximos días y da por terminadas las que ya pasaron.
 */
@Component
public class ProgramacionJob {

    private static final Logger log = LoggerFactory.getLogger(ProgramacionJob.class);
    private final ProgramacionService programacion;

    public ProgramacionJob(ProgramacionService programacion) {
        this.programacion = programacion;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void alIniciar() {
        ejecutar();
    }

    @Scheduled(cron = "${programacion.cron:0 5 * * * *}")
    public void cadaHora() {
        ejecutar();
    }

    private void ejecutar() {
        try {
            programacion.finalizarPasadas();
            programacion.generar();
        } catch (RuntimeException e) {
            // Un fallo puntual (por ejemplo, la base aún no responde) se reintenta en la próxima hora.
            log.warn("No se pudo ejecutar la programación automática: {}", e.getMessage());
        }
    }
}
