package com.cinema.ticket.repository;

import com.cinema.ticket.model.Ticket;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface TicketRepository extends JpaRepository<Ticket, Integer> {
    List<Ticket> findByUserId(Integer userId);
    List<Ticket> findByShowingId(Integer showingId);
    List<Ticket> findByStatus(String status);
    boolean existsByShowingIdAndSeat(Integer showingId, String seat);
}
