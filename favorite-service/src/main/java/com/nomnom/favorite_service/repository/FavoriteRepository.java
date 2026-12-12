package com.nomnom.favorite_service.repository;

import com.nomnom.favorite_service.entity.FavoriteEntity;
import com.nomnom.favorite_service.entity.FavoriteEntityId;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface FavoriteRepository extends JpaRepository<FavoriteEntity, FavoriteEntityId> {

    @Modifying
    @Query("delete from FavoriteEntity favorite where favorite.id = :id")
    void remove(@Param("id") FavoriteEntityId id);

    List<FavoriteEntity> findByIdUserIdAndDeletedAtIsNullOrderByIdRecipeIdDesc(Long userId, Pageable page);

    List<FavoriteEntity> findByIdUserIdAndIdRecipeIdLessThanAndDeletedAtIsNullOrderByIdRecipeIdDesc(
            Long userId, Long cursor, Pageable page);

    @Modifying
    @NativeQuery("""
            UPDATE favorites
            SET deleted_at = CASE
                    WHEN NOT :restored THEN LEAST(deleted_at, :occurredAt)
                    WHEN NOT recipe_removed AND deleted_at > :cutoff THEN NULL
                    ELSE deleted_at END,
                user_removed = NOT :restored
            WHERE user_id = :targetId
            """)
    void applyUserEvent(@Param("targetId") Long userId, @Param("restored") boolean restored,
                        @Param("occurredAt") Instant occurredAt, @Param("cutoff") Instant cutoff);

    @Modifying
    @NativeQuery("""
            UPDATE favorites
            SET deleted_at = CASE
                    WHEN NOT :restored THEN LEAST(deleted_at, :occurredAt)
                    WHEN NOT user_removed AND deleted_at > :cutoff THEN NULL
                    ELSE deleted_at END,
                recipe_removed = NOT :restored
            WHERE recipe_id = :targetId
            """)
    void applyRecipeEvent(@Param("targetId") Long recipeId, @Param("restored") boolean restored,
                          @Param("occurredAt") Instant occurredAt, @Param("cutoff") Instant cutoff);

    @Modifying
    @Query("delete from FavoriteEntity favorite where favorite.deletedAt <= :cutoff")
    void purgeExpired(@Param("cutoff") Instant cutoff);
}
