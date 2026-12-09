package com.cinema.gateway.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TokensRevocadosTest {

    private final TokensRevocados revocados = new TokensRevocados();

    @Test
    void tokenRevocadoPorEventoDeKafkaEsRechazado() {
        long dentroDeUnaHora = System.currentTimeMillis() + 3_600_000;
        revocados.alRevocar("{\"hash\":\"" + TokensRevocados.sha256("abc.def.ghi")
                + "\",\"expiraEn\":" + dentroDeUnaHora + "}");

        assertTrue(revocados.estaRevocado("abc.def.ghi"));
        assertFalse(revocados.estaRevocado("otro.token.valido"));
    }

    @Test
    void tokensYaExpiradosNoSeGuardan() {
        revocados.registrar(TokensRevocados.sha256("viejo"), System.currentTimeMillis() - 1);
        assertFalse(revocados.estaRevocado("viejo"));
    }

    @Test
    void mensajeMalformadoNoRompeElConsumidor() {
        revocados.alRevocar("no-es-json");
        assertFalse(revocados.estaRevocado("x"));
    }
}
