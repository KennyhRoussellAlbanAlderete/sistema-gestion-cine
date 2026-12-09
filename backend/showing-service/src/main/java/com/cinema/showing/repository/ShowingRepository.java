package com.cinema.showing.repository;

import com.cinema.showing.model.Showing;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;

public interface ShowingRepository extends JpaRepository<Showing, Integer> {
    List<Showing> findByStatus(String status);
    List<Showing> findByMovieId(Integer movieId);
    List<Showing> findByShowDate(LocalDate showDate);
    List<Showing> findByStatusAndShowDateGreaterThanEqual(String status, LocalDate date);
}
