package com.accessablemumbai.web.persistence.repository;

import com.accessablemumbai.web.persistence.entity.VerificationEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Spring Data JPA repository for {@link VerificationEntity}. */
public interface VerificationRepository extends JpaRepository<VerificationEntity, Long> {

    List<VerificationEntity> findByBarrierIdOrderByVerifiedAtDesc(Long barrierId);
}
