package com.cinema.payment.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class PagoJob {

    private final PagoService pagos;

    public PagoJob(PagoService pagos) {
        this.pagos = pagos;
    }

    @Scheduled(fixedDelayString = "${pagos.revision-ms:20000}", initialDelay = 30000)
    public void revisar() {
        pagos.revisar();
    }
}
