package com.accessablemumbai.web.persistence.repository;

import com.accessablemumbai.web.persistence.entity.RouteEdgeEntity;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data JPA repository for {@link RouteEdgeEntity}. */
public interface RouteEdgeRepository extends JpaRepository<RouteEdgeEntity, Long> {
}
