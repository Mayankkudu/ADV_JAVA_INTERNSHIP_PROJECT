package com.accessablemumbai.web.persistence.repository;

import com.accessablemumbai.web.persistence.entity.FacilityEntity;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data JPA repository for {@link FacilityEntity}. */
public interface FacilityRepository extends JpaRepository<FacilityEntity, Long> {
}
