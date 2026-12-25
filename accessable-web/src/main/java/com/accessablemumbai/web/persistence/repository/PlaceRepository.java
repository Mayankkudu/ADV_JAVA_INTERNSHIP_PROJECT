package com.accessablemumbai.web.persistence.repository;

import com.accessablemumbai.web.persistence.entity.PlaceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/** Spring Data JPA repository for {@link PlaceEntity}. */
public interface PlaceRepository extends JpaRepository<PlaceEntity, Long> {

    List<PlaceEntity> findAllByOrderByNameAsc();

    @Query("""
            SELECT p FROM PlaceEntity p
            WHERE (:query IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', :query, '%')))
              AND (:category IS NULL OR LOWER(p.category) = LOWER(:category))
            ORDER BY p.name ASC, p.placeId ASC
            """)
    List<PlaceEntity> search(@Param("query") String query, @Param("category") String category);
}
