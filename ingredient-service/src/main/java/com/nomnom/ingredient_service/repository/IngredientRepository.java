package com.nomnom.ingredient_service.repository;

import com.nomnom.ingredient.grpc.IngredientInfo;
import com.nomnom.ingredient_service.entity.IngredientEntity;
import com.nomnom.ingredient_service.mapper.IngredientTitleProjection;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface IngredientRepository extends JpaRepository<IngredientEntity, Long> {

    @Modifying
    @NativeQuery("""
            UPDATE ingredients SET will_removed_at = :deadline
            WHERE id = :ingredient_id AND will_removed_at IS NULL
            """)
    int markRemoved(@Param("ingredient_id") Long ingredientId, @Param("deadline") Instant deadline);

    @NativeQuery("SELECT EXISTS (SELECT 1 FROM ingredients WHERE title = :title)")
    boolean existsByTitle(@Param("title") String title);

    List<IngredientEntity> findByTitleContainingIgnoreCaseOrderByTitleAscIdAsc(String title, Pageable page);

    boolean existsByPreviewUrl(String previewUrl);

    Long countByIdIn(List<Long> ids);

    @NativeQuery("SELECT i.id, i.title FROM ingredients i WHERE i.id IN :ids AND i.will_removed_at IS NULL")
    List<IngredientTitleProjection> findTitlesByIds(@Param("ids") List<Long> ids);

    @Modifying
    @NativeQuery("""
            DELETE FROM ingredients WHERE will_removed_at <= CURRENT_TIMESTAMP
            """)
    void purgeExpired();
}
