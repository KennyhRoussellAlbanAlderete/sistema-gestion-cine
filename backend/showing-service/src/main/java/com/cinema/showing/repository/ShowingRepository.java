package com.cinema.showing.repository;

import com.cinema.showing.model.Showing;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public interface ShowingRepository extends JpaRepository<Showing, Integer> {

    List<Showing> findByStatus(String status);

    List<Showing> findByMovieId(Integer movieId);

    List<Showing> findByShowDate(LocalDate showDate);

    List<Showing> findByStatusAndShowDateGreaterThanEqual(String status, LocalDate date);

    boolean existsByRoomAndShowDateAndShowTimeAndStatusNot(String room, LocalDate date, LocalTime time, String status);

    boolean existsByRoomAndShowDateAndShowTimeAndStatusNotAndIdNot(String room, LocalDate date, LocalTime time,
                                                                   String status, Integer id);

    /**
     * Descuenta un asiento en una sola sentencia UPDATE condicionada: dos compras
     * simultáneas no pueden dejar el contador en un valor incorrecto ni negativo.
     *
     * @return 1 si se reservó, 0 si no hay asientos o la función no está programada
     */
    @Modifying(clearAutomatically = true)
    @Query("""
            update Showing s set s.availableSeats = s.availableSeats - 1
            where s.id = :id and s.availableSeats > 0 and s.status = 'SCHEDULED'
            """)
    int reservarAsiento(@Param("id") Integer id);

    /** Devuelve un asiento sin superar nunca la capacidad de la sala. */
    @Modifying(clearAutomatically = true)
    @Query("""
            update Showing s set s.availableSeats = s.availableSeats + 1
            where s.id = :id and s.availableSeats < s.capacity
            """)
    int liberarAsiento(@Param("id") Integer id);

    /** Cualquier función en esa sala y horario, incluso cancelada: el generador no la vuelve a crear. */
    boolean existsByRoomAndShowDateAndShowTime(String room, LocalDate showDate, LocalTime showTime);

    /** Las funciones programadas que empezaron antes del corte pasan a FINISHED. */
    @Modifying(clearAutomatically = true)
    @Query("""
            update Showing s set s.status = 'FINISHED'
            where s.status = 'SCHEDULED'
              and (s.showDate < :fecha or (s.showDate = :fecha and s.showTime < :hora))
            """)
    int finalizarAnterioresA(@Param("fecha") LocalDate fecha, @Param("hora") LocalTime hora);
}
