package com.cinema.movie.repository;

import com.cinema.movie.model.Movie;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface MovieRepository extends JpaRepository<Movie, Integer> {
    List<Movie> findByStatus(String status);
    List<Movie> findByGenre(String genre);
}
