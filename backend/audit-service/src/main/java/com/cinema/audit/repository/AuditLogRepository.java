package com.cinema.audit.repository;

import com.cinema.audit.model.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    List<AuditLog> findAllByOrderByOccurredAtDesc();

    List<AuditLog> findByServiceOrderByOccurredAtDesc(String service);

    List<AuditLog> findByEntityOrderByOccurredAtDesc(String entity);

    List<AuditLog> findByPerformedByOrderByOccurredAtDesc(String performedBy);

    List<AuditLog> findByActionOrderByOccurredAtDesc(String action);
}
