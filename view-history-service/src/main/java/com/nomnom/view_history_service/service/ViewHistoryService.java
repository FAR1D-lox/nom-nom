package com.nomnom.view_history_service.service;

import com.nomnom.RecipeViewedEvent;
import com.nomnom.view_history_service.mapper.ResponseViewHistoryDto;

import java.util.List;

public interface ViewHistoryService {

    List<ResponseViewHistoryDto> getViews(Long userId, Long cursor, int size);

    void addView(RecipeViewedEvent event);

    void removeView(Long userId, Long recipeId);
}
