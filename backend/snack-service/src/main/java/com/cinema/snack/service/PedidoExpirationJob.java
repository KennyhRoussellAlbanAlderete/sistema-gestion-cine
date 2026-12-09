package com.cinema.snack.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Devuelve al stock los pedidos de dulcería que quedaron sin pagar. */
@Component
public class PedidoExpirationJob {

    private static final Logger log = LoggerFactory.getLogger(PedidoExpirationJob.class);

    private final SnackService snackService;
    private final int minutos;

    public PedidoExpirationJob(SnackService snackService,
                               @Value("${app.pedidos.minutos-expiracion:15}") int minutos) {
        this.snackService = snackService;
        this.minutos = minutos;
    }

    @Scheduled(fixedDelayString = "${app.pedidos.revision-ms:60000}")
    public void expirar() {
        try {
            int n = snackService.expirarPendientes(minutos);
            if (n > 0) {
                log.info("Se cancelaron {} pedidos de dulcería sin pagar", n);
            }
        } catch (RuntimeException e) {
            log.error("Error al expirar pedidos", e);
        }
    }
}
