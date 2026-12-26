package com.accessablemumbai.web.persistence.repository;

import com.accessablemumbai.web.persistence.entity.RouteNodeEntity;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data JPA repository for {@link RouteNodeEntity}. */
public interface RouteNodeRepository extends JpaRepository<RouteNodeEntity, Long> {
}
