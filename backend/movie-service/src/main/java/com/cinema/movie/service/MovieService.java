package com.cinema.movie.service;

import com.cinema.common.web.Errores;
import com.cinema.movie.client.ShowingClient;
import com.cinema.movie.kafka.AuditEventPublisher;
import com.cinema.movie.model.Movie;
import com.cinema.movie.repository.MovieRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class MovieService {

    @Autowired
    private MovieRepository movieRepository;

    @Autowired
    private AuditEventPublisher auditEventPublisher;

    @Autowired
    private ShowingClient showingClient;

    private String currentUsername() {
        try {
            Object principal = SecurityContextHolder.getContext()
                    .getAuthentication().getPrincipal();
            return principal != null ? principal.toString() : "sistema";
        } catch (Exception e) {
            return "sistema";
        }
    }

    public List<Movie> getAllMovies() {
        return movieRepository.findAll();
    }

    public Movie getMovieById(Integer id) {
        return movieRepository.findById(id)
                .orElseThrow(() -> new Errores.NoEncontrado("Película no encontrada con ID: " + id));
    }

    public List<Movie> getActiveMovies() {
        return movieRepository.findByStatus("ACTIVE");
    }

    public List<Movie> getMoviesByGenre(String genre) {
        return movieRepository.findByGenre(genre);
    }

    public Movie createMovie(Movie movie) {
        Movie saved = movieRepository.save(movie);
        auditEventPublisher.publicar("Movie", String.valueOf(saved.getId()),
                "CREATE", currentUsername(), "Película creada: " + saved.getTitle());
        return saved;
    }

    public Movie updateMovie(Integer id, Movie movieData) {
        Movie movie = getMovieById(id);
        movie.setTitle(movieData.getTitle());
        movie.setGenre(movieData.getGenre());
        movie.setDuration(movieData.getDuration());
        movie.setDescription(movieData.getDescription());
        movie.setStatus(movieData.getStatus());
        movie.setImageUrl(movieData.getImageUrl());
        Movie saved = movieRepository.save(movie);
        auditEventPublisher.publicar("Movie", String.valueOf(saved.getId()),
                "UPDATE", currentUsername(), "Película actualizada: " + saved.getTitle());
        return saved;
    }

    /**
     * Una película con funciones (aunque sean pasadas) tiene boletos y ventas que la
     * referencian: en ese caso se debe desactivar en lugar de eliminarla.
     */
    public void deleteMovie(Integer id) {
        Movie movie = getMovieById(id);
        List<Map<String, Object>> funciones;
        try {
            funciones = showingClient.getShowingsByMovie(id);
        } catch (RuntimeException e) {
            throw new Errores.Conflicto("No se pudo verificar las funciones de la película; inténtalo más tarde");
        }
        if (funciones != null && !funciones.isEmpty()) {
            throw new Errores.Conflicto("La película tiene " + funciones.size()
                    + " función(es) registradas: desactívala en lugar de eliminarla");
        }
        movieRepository.delete(movie);
        auditEventPublisher.publicar("Movie", String.valueOf(id),
                "DELETE", currentUsername(), "Película eliminada: " + movie.getTitle());
    }
}
