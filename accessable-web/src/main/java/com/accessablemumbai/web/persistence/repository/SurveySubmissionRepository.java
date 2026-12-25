package com.accessablemumbai.web.persistence.repository;

import com.accessablemumbai.web.persistence.entity.ReviewStatus;
import com.accessablemumbai.web.persistence.entity.SurveySubmissionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Spring Data JPA repository for {@link SurveySubmissionEntity}. */
public interface SurveySubmissionRepository extends JpaRepository<SurveySubmissionEntity, Long> {

    List<SurveySubmissionEntity> findByStatusOrderBySubmittedAtDescSurveyIdDesc(ReviewStatus status);

    List<SurveySubmissionEntity> findByUserIdOrderBySubmittedAtDescSurveyIdDesc(Long userId);

    List<SurveySubmissionEntity> findByUserIdAndStatusOrderBySubmittedAtDescSurveyIdDesc(Long userId, ReviewStatus status);

    List<SurveySubmissionEntity> findAllByOrderBySubmittedAtDescSurveyIdDesc();
}
