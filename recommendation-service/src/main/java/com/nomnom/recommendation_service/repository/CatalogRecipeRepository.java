package com.nomnom.recommendation_service.repository;

import com.nomnom.recommendation_service.entity.CatalogRecipe;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface CatalogRecipeRepository extends JpaRepository<CatalogRecipe, Long> {

    List<CatalogRecipe> findByVisibleTrue();

    List<CatalogRecipe> findByVisibleTrueAndCreatedAtAfter(Instant cutoff);

    @NativeQuery("""
            SELECT 1 FROM pg_advisory_xact_lock(hashtextextended('recommendation:recipe:' || CAST(:recipeId AS text), 0))
            """)
    Integer lockRecipe(@Param("recipeId") long recipeId);

    @NativeQuery("SELECT pg_try_advisory_xact_lock(hashtextextended('recommendation:refresh', 0))")
    boolean tryLockRefresh();
}
