package com.nomnom.view_history_service.controller;

import com.nomnom.view_history_service.mapper.ResponseViewHistoryDto;
import com.nomnom.view_history_service.service.ViewHistoryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@Slf4j
@RequestMapping("/view-history")
@PreAuthorize("isAuthenticated()")
@RequiredArgsConstructor
public class ViewHistoryController {

    private final ViewHistoryService viewHistoryService;

    @GetMapping("/all")
    public List<ResponseViewHistoryDto> getViews(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(required = false) Long cursor,
            @RequestParam(defaultValue = "40") int size) {
        log.info("Called 'getViews'");
        Long userId = Long.parseLong(userDetails.getUsername());
        return viewHistoryService.getViews(userId, cursor, size);
    }

    @DeleteMapping("/{recipeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeView(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable("recipeId") Long recipeId) {
        log.info("Called 'removeView'");
        Long userId = Long.parseLong(userDetails.getUsername());
        viewHistoryService.removeView(userId, recipeId);
    }
}
