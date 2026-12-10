package com.cinema.showing.kafka;

import com.cinema.showing.model.Showing;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Avisa por Kafka que una función se canceló. sale-service lo escucha y anula
 * automáticamente las ventas y reservas de esa función.
 */
@Component
public class FuncionCanceladaPublisher {

    public static final String TOPIC = "funcion-cancelada";
    private static final Logger log = LoggerFactory.getLogger(FuncionCanceladaPublisher.class);

    private final KafkaTemplate<String, String> kafka;
    private final ObjectMapper json;

    public FuncionCanceladaPublisher(KafkaTemplate<String, String> kafka, ObjectMapper json) {
        this.kafka = kafka;
        this.json = json;
    }

    public void publicar(Showing s) {
        try {
            Map<String, Object> evento = new LinkedHashMap<>();
            evento.put("showingId", s.getId());
            evento.put("movieTitle", s.getMovieTitle());
            evento.put("room", s.getRoom());
            evento.put("showDate", String.valueOf(s.getShowDate()));
            evento.put("showTime", String.valueOf(s.getShowTime()));
            // La clave es la función: si se reenvía, cae en la misma partición y en orden.
            kafka.send(TOPIC, String.valueOf(s.getId()), json.writeValueAsString(evento));
        } catch (Exception e) {
            log.error("No se pudo publicar la cancelación de la función {}: {}", s.getId(), e.getMessage());
            throw new IllegalStateException("No se pudo notificar la cancelación; inténtalo de nuevo", e);
        }
    }
}
