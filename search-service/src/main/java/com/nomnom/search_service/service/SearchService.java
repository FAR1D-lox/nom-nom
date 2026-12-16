package com.nomnom.search_service.service;

import com.nomnom.search_service.mapper.RequestSearchRecipeIngredientDto;
import com.nomnom.search_service.mapper.ResponseSearchRecipeDto;
import com.nomnom.search_service.mapper.ResponseSearchUserDto;

import java.util.List;

public interface SearchService {
    List<ResponseSearchRecipeDto> getRecipesByTitle(
            String title,
            int offset,
            int size);

    List<ResponseSearchRecipeDto> getRecipesByIngredient(
            Long ingredientId,
            int offset,
            int size);

    List<ResponseSearchRecipeDto> getRecipesByIngredients(List<Long> ingredientIds, int offset, int size);

    List<ResponseSearchRecipeDto> getRecipesByAvailableIngredients(
            List<RequestSearchRecipeIngredientDto> ingredients,
            int offset,
            int size);

    List<ResponseSearchUserDto> getUsersByName(
            String name,
            int offset,
            int size);
}
