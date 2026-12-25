package com.accessablemumbai.web.persistence.repository;

import com.accessablemumbai.web.persistence.entity.PreferencesEntity;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data JPA repository for {@link PreferencesEntity}. */
public interface PreferencesRepository extends JpaRepository<PreferencesEntity, Long> {
}
