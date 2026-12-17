package com.nomnom.view_history_service.service.impl;

import com.nomnom.RecipeViewedEvent;
import com.nomnom.view_history_service.grpc.RecipeClient;
import com.nomnom.view_history_service.exception.InvalidViewHistoryPageSizeException;
import com.nomnom.view_history_service.mapper.ResponseViewHistoryDto;
import com.nomnom.view_history_service.mapper.ViewHistoryMapper;
import com.nomnom.view_history_service.repository.ViewHistoryRepository;
import com.nomnom.view_history_service.repository.ViewHistoryRepository.ViewRow;
import com.nomnom.view_history_service.service.ViewHistoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ViewHistoryServiceImpl implements ViewHistoryService {

    private static final int CURSOR_PAGE_NUMBER = 0;
    private static final int MIN_PAGE_SIZE = 1;
    private static final int MAX_PAGE_SIZE = 100;

    private final ViewHistoryRepository viewHistoryRepository;
    private final ViewHistoryMapper viewHistoryMapper;
    private final RecipeClient recipeClient;

    @Override
    @Transactional
    public void addView(RecipeViewedEvent event) {
        if (event == null || event.recipeId() == null || event.userId() == null
                || event.eventId() == null || event.viewedAt() == null) {
            throw new IllegalArgumentException("Invalid recipe view event");
        }
        viewHistoryRepository.recordView(event.userId(), event.recipeId(), event.eventId(), event.viewedAt(), event.title());
    }

    @Override
    @Transactional
    public void removeView(Long userId, Long recipeId) {
        viewHistoryRepository.markRemoved(userId, recipeId, Instant.now());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ResponseViewHistoryDto> getViews(Long userId, Long cursor, int size) {
        if (size < MIN_PAGE_SIZE || size > MAX_PAGE_SIZE) {
            throw new InvalidViewHistoryPageSizeException(
                    "Size must be between " + MIN_PAGE_SIZE + " and " + MAX_PAGE_SIZE);
        }
        PageRequest page = PageRequest.of(CURSOR_PAGE_NUMBER, size);
        List<ViewRow> entries = cursor == null
                ? viewHistoryRepository.findByIdUserIdAndRemovedAtIsNullOrderByEventIdDesc(userId, page)
                : viewHistoryRepository.findByIdUserIdAndRemovedAtIsNullAndEventIdLessThanOrderByEventIdDesc(
                        userId, cursor, page);
        Map<Long, String> titles = recipeClient.getTitles(entries.stream()
                .filter(row -> row.getTitle() == null)
                .map(row -> row.getId().recipeId())
                .toList());
        return entries.stream()
                .map(row -> viewHistoryMapper.toResponseDto(row,
                        row.getTitle() == null ? titles.get(row.getId().recipeId()) : row.getTitle()))
                .toList();
    }
}
