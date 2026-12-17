package com.nomnom.search_service.service;

import com.nomnom.search_service.mapper.RequestSearchRecipeIngredientDto;
import com.nomnom.search_service.mapper.ResponseSearchIngredientDto;
import com.nomnom.search_service.mapper.ResponseSearchRecipeDto;
import com.nomnom.search_service.mapper.ResponseSearchUserDto;

import java.util.List;

public interface SearchService {
    List<ResponseSearchIngredientDto> getIngredientsByTitle(String title, int page, int size);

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

    List<ResponseSearchRecipeDto> getRecipesByTitle(String title, int offset, int size, boolean canModerate);

    List<ResponseSearchRecipeDto> getRecipesByIngredients(List<Long> ids, int offset, int size, boolean canModerate);

    List<ResponseSearchRecipeDto> getRecipesByAvailableIngredients(
            List<RequestSearchRecipeIngredientDto> ingredients, int offset, int size, boolean canModerate);

    List<ResponseSearchUserDto> getUsersByName(String name, int offset, int size, Long userId, boolean canModerate);

    List<ResponseSearchUserDto> getUsersByName(
            String name,
            int offset,
            int size);
}
