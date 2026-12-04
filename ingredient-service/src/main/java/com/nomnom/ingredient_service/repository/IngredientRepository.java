package com.nomnom.ingredient_service.repository;

import com.nomnom.ingredient.grpc.IngredientInfo;
import com.nomnom.ingredient_service.entity.IngredientEntity;
import com.nomnom.ingredient_service.mapper.IngredientTitleProjection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface IngredientRepository extends JpaRepository<IngredientEntity, Long> {

    @Modifying
    @NativeQuery("DELETE FROM ingredients WHERE id = :ingredient_id")
    Long deleteByIdAndReturnCount(@Param("ingredient_id") Long ingredientId);

    boolean existsByTitle(String title);

    Long countByIdIn(List<Long> ids);

    @NativeQuery("SELECT i.id, i.title FROM ingredients i WHERE i.id IN :ids")
    List<IngredientTitleProjection> findTitlesByIds(@Param("ids") List<Long> ids);


}
