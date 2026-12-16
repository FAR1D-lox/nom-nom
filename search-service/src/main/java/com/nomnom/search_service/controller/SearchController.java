package com.nomnom.search_service.controller;

import com.nomnom.search_service.mapper.RequestSearchRecipeIngredientDto;
import com.nomnom.search_service.mapper.ResponseSearchRecipeDto;
import com.nomnom.search_service.mapper.ResponseSearchUserDto;
import com.nomnom.search_service.service.SearchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@Slf4j
@RequestMapping("/search")
public class SearchController {

    private final SearchService service;

    @GetMapping("recipes/by-title")
    public List<ResponseSearchRecipeDto> showRecipesByTitle(
            @RequestParam String title,
            @RequestParam(defaultValue = "0") int offset,
            @RequestParam(defaultValue = "40") int size
    ) {
        log.info("Called 'showRecipesByTitle'");
        return service.getRecipesByTitle(title, offset, size);
    }

    @GetMapping("recipes/by-ingredient/{ingredientId}")
    public List<ResponseSearchRecipeDto> showRecipesByIngredient(
            @PathVariable("ingredientId") Long ingredientId,
            @RequestParam(defaultValue = "0") int offset,
            @RequestParam(defaultValue = "20") int size
    ) {
        log.info("Called 'showRecipesByIngredient'");
        return service.getRecipesByIngredient(ingredientId, offset, size);
    }

    @PostMapping("recipes/by-stock")
    public List<ResponseSearchRecipeDto> showRecipesByAvailableIngredients(
            @RequestBody List<RequestSearchRecipeIngredientDto> ingredients,
            @RequestParam(defaultValue = "0") int offset,
            @RequestParam(defaultValue = "40") int size
    ) {
        log.info("Called 'showRecipesByAvailableIngredients'");
        return service.getRecipesByAvailableIngredients(ingredients, offset, size);
    }

    @GetMapping("recipes/by-ingredients")
    public List<ResponseSearchRecipeDto> showRecipesByIngredients(
            @RequestParam List<Long> ingredientIds,
            @RequestParam(defaultValue = "0") int offset,
            @RequestParam(defaultValue = "40") int size) {
        return service.getRecipesByIngredients(ingredientIds, offset, size);
    }

    @GetMapping("users/by-name")
    public List<ResponseSearchUserDto> showUsersByName(
            @RequestParam String name,
            @RequestParam(defaultValue = "0") int offset,
            @RequestParam(defaultValue = "40") int size
    ) {
        log.info("Called 'showUsersByName'");
        return service.getUsersByName(name, offset, size);
    }
}
