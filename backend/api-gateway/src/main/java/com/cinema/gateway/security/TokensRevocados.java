package com.cinema.gateway.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lista en memoria de tokens cerrados con logout (hash SHA-256 → expiración).
 * Se alimenta del topic "token-revocado" que publica auth-service.
 */
@Component
public class TokensRevocados {

    private static final Logger log = LoggerFactory.getLogger(TokensRevocados.class);

    private final Map<String, Long> revocados = new ConcurrentHashMap<>();
    private final ObjectMapper mapper = new ObjectMapper();

    @KafkaListener(topics = "token-revocado")
    public void alRevocar(String mensaje) {
        try {
            JsonNode n = mapper.readTree(mensaje);
            registrar(n.get("hash").asText(), n.get("expiraEn").asLong());
        } catch (Exception e) {
            log.warn("Mensaje de token revocado inválido: {}", e.getMessage());
        }
    }

    void registrar(String hash, long expiraEnMillis) {
        if (expiraEnMillis > System.currentTimeMillis()) {
            revocados.put(hash, expiraEnMillis);
        }
    }

    public boolean estaRevocado(String token) {
        String hash = sha256(token);
        Long expira = revocados.get(hash);
        if (expira == null) {
            return false;
        }
        if (expira <= System.currentTimeMillis()) {
            revocados.remove(hash); // ya expiró por tiempo: no hace falta recordarlo
            return false;
        }
        return true;
    }

    static String sha256(String token) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
