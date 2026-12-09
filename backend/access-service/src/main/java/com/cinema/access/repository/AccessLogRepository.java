package com.cinema.access.repository;

import com.cinema.access.model.AccessLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface AccessLogRepository extends JpaRepository<AccessLog, Integer> {

    List<AccessLog> findByTicketId(Integer ticketId);

    List<AccessLog> findByValidatedBy(String validatedBy);

    List<AccessLog> findByStatus(String status);
}
