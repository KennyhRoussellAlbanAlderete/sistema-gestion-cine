package com.cinema.movie.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;
import java.util.Map;

/** name debe coincidir con spring.application.name de showing-service. */
@FeignClient(name = "showing-service")
public interface ShowingClient {

    @GetMapping("/api/showings/movie/{movieId}")
    List<Map<String, Object>> getShowingsByMovie(@PathVariable("movieId") Integer movieId);
}
