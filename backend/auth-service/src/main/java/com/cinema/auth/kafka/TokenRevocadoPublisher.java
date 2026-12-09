package com.cinema.auth.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Publica en "token-revocado" el hash de cada token cerrado con logout. El API Gateway
 * consume este topic y rechaza esos tokens en TODOS los microservicios, no solo aquí.
 */
@Component
public class TokenRevocadoPublisher {

    public static final String TOPIC = "token-revocado";
    private static final Logger log = LoggerFactory.getLogger(TokenRevocadoPublisher.class);

    private final KafkaTemplate<String, String> kafka;
    private final ObjectMapper mapper;

    public TokenRevocadoPublisher(KafkaTemplate<String, String> kafka, ObjectMapper mapper) {
        this.kafka = kafka;
        this.mapper = mapper;
    }

    public void publicar(String hashToken, long expiraEnMillis) {
        try {
            kafka.send(TOPIC, hashToken, mapper.writeValueAsString(
                    Map.of("hash", hashToken, "expiraEn", expiraEnMillis)));
        } catch (Exception e) {
            log.error("No se pudo publicar la revocación del token", e);
        }
    }
}
