package com.accessablemumbai.web.persistence.repository;

import com.accessablemumbai.web.persistence.entity.AuditLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Spring Data JPA repository for {@link AuditLogEntity}. */
public interface AuditLogRepository extends JpaRepository<AuditLogEntity, Long> {

    List<AuditLogEntity> findByEntityTypeAndEntityIdOrderByCreatedAtDescLogIdDesc(String entityType, Long entityId);
}
