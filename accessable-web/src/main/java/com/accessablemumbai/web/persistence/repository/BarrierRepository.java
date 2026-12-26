package com.accessablemumbai.web.persistence.repository;

import com.accessablemumbai.web.persistence.entity.BarrierEntity;
import com.accessablemumbai.web.persistence.entity.ReviewStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Spring Data JPA repository for {@link BarrierEntity}. */
public interface BarrierRepository extends JpaRepository<BarrierEntity, Long> {

    List<BarrierEntity> findByStatusOrderByReportedAtDescBarrierIdDesc(ReviewStatus status);

    List<BarrierEntity> findAllByOrderByReportedAtDescBarrierIdDesc();
}
