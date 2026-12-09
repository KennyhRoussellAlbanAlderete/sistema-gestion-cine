package com.cinema.ticket.repository;

import com.cinema.ticket.model.Ticket;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface TicketRepository extends JpaRepository<Ticket, Integer> {

    List<Ticket> findByUserId(Integer userId);

    List<Ticket> findByShowingId(Integer showingId);

    List<Ticket> findByStatus(String status);

    /** Asiento ocupado = cualquier boleto no cancelado de esa función. */
    boolean existsByShowingIdAndSeatLock(Integer showingId, String seatLock);

    @Query("select t.seat from Ticket t where t.showingId = :showingId and t.status <> 'CANCELLED'")
    List<String> asientosOcupados(@Param("showingId") Integer showingId);

    List<Ticket> findByStatusAndCreatedAtBefore(String status, LocalDateTime limite);
}
