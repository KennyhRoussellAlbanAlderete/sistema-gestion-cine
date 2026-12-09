package com.cinema.ticket.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Cada minuto cancela las reservas no pagadas después del plazo configurado,
 * para que un carrito abandonado no bloquee asientos indefinidamente.
 */
@Component
public class ReservaExpirationJob {

    private static final Logger log = LoggerFactory.getLogger(ReservaExpirationJob.class);

    private final TicketService ticketService;
    private final int minutos;

    public ReservaExpirationJob(TicketService ticketService,
                                @Value("${app.reservas.minutos-expiracion:15}") int minutos) {
        this.ticketService = ticketService;
        this.minutos = minutos;
    }

    @Scheduled(fixedDelayString = "${app.reservas.revision-ms:60000}")
    public void expirar() {
        try {
            int n = ticketService.expirarReservasVencidas(minutos);
            if (n > 0) {
                log.info("Se liberaron {} asientos de reservas vencidas", n);
            }
        } catch (RuntimeException e) {
            log.error("Error al expirar reservas", e);
        }
    }
}
