package com.nomnom.recommendation_service.repository;

import com.nomnom.recommendation_service.entity.RecipeInteraction;
import com.nomnom.recommendation_service.entity.RecipeInteraction.Key;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public interface RecipeInteractionRepository extends JpaRepository<RecipeInteraction, Key> {

    List<RecipeInteraction> findByIdUserId(Long userId);

    List<RecipeInteraction> findByIdUserIdIn(List<Long> userIds);

    @Query("SELECT DISTINCT i.id.userId FROM RecipeInteraction i WHERE i.id.userId > :lastUserId ORDER BY i.id.userId")
    List<Long> findUserIdsAfter(@Param("lastUserId") long lastUserId, Pageable pageable);

    @Modifying
    @NativeQuery("""
            WITH new_view AS (
                INSERT INTO counted_recipe_views (user_id, recipe_id, view_day)
                VALUES (:userId, :recipeId, :viewDay)
                ON CONFLICT (user_id, recipe_id, view_day) DO NOTHING
                RETURNING user_id, recipe_id
            )
            INSERT INTO recipe_interactions (user_id, recipe_id, views)
            SELECT user_id, recipe_id, 1 FROM new_view
            ON CONFLICT (user_id, recipe_id) DO UPDATE SET views = recipe_interactions.views + 1
            """)
    void countDailyView(
            @Param("userId") Long userId,
            @Param("recipeId") Long recipeId,
            @Param("viewDay") LocalDate viewDay
    );

    @Modifying
    @NativeQuery("""
            INSERT INTO recipe_interactions (user_id, recipe_id, views, reaction, reaction_event_id)
            VALUES (:userId, :recipeId, 0, :reaction, :eventId)
            ON CONFLICT (user_id, recipe_id) DO UPDATE SET
                reaction = EXCLUDED.reaction, reaction_event_id = EXCLUDED.reaction_event_id
            WHERE recipe_interactions.reaction_event_id IS NULL
               OR recipe_interactions.reaction_event_id < EXCLUDED.reaction_event_id
            """)
    void applyReaction(
            @Param("userId") Long userId,
            @Param("recipeId") Long recipeId,
            @Param("reaction") String reaction,
            @Param("eventId") Long eventId
    );

    @NativeQuery("""
            SELECT i.recipe_id AS "recipeId", SUM(i.views + CASE i.reaction
                WHEN 'LIKE' THEN 20 WHEN 'DISLIKE' THEN -5 ELSE 0 END) AS score
            FROM recipe_interactions i JOIN recommendation_recipes r ON r.id = i.recipe_id
            WHERE r.visible AND r.created_at > :cutoff
            GROUP BY i.recipe_id
            """)
    List<Popularity> calculatePopularity(@Param("cutoff") Instant cutoff);

    interface Popularity {
        Long getRecipeId();
        double getScore();
    }
}
