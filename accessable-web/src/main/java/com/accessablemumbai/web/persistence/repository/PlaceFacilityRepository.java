package com.accessablemumbai.web.persistence.repository;

import com.accessablemumbai.web.persistence.entity.PlaceFacilityEntity;
import com.accessablemumbai.web.persistence.entity.PlaceFacilityId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/** Spring Data JPA repository for {@link PlaceFacilityEntity}. */
public interface PlaceFacilityRepository extends JpaRepository<PlaceFacilityEntity, PlaceFacilityId> {

    @Query("""
            SELECT pf FROM PlaceFacilityEntity pf
            JOIN FETCH pf.facility f
            WHERE pf.id.placeId = :placeId
            ORDER BY f.category ASC, f.facilityName ASC
            """)
    List<PlaceFacilityEntity> findDetailedByPlaceId(@Param("placeId") Long placeId);
}
