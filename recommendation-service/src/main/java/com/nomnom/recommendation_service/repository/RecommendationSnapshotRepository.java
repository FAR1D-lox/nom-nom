package com.nomnom.recommendation_service.repository;

import com.nomnom.recommendation_service.entity.RecommendationSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecommendationSnapshotRepository extends JpaRepository<RecommendationSnapshot, Long> {
}
