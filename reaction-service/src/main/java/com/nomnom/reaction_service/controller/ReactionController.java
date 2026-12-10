package com.nomnom.reaction_service.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import com.nomnom.reaction_service.enums.ReactedType;
import com.nomnom.reaction_service.mapper.RequestReactionDto;
import com.nomnom.reaction_service.mapper.ResponseReactionsDto;
import com.nomnom.reaction_service.mapper.ResponseUserReactionDto;
import com.nomnom.reaction_service.service.ReactionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/reactions")
public class ReactionController {

    private final ReactionService reactionService;

    @GetMapping("/comments/{id}")
    public ResponseReactionsDto showCommentReactions(
            @PathVariable("id") Long reactedId) {
        log.info("Called 'showCommentReactions'");
        return reactionService.getReactions(reactedId, ReactedType.COMMENT);
    }

    @GetMapping("/recipes/{id}")
    public ResponseReactionsDto showRecipeReactions(
            @PathVariable("id") Long reactedId) {
        log.info("Called 'showRecipeReactions'");
        return reactionService.getReactions(reactedId, ReactedType.RECIPE);
    }

    @PreAuthorize("isAuthenticated()")
    @GetMapping("/comments/{id}/user")
    public ResponseUserReactionDto showUserReactionComment(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable("id") Long reactedId) {
        log.info("Called 'showUserReactionComment");
        Long userId = getUserId(userDetails);
        return reactionService.getUserReaction(userId, reactedId, ReactedType.COMMENT);
    }

    @PreAuthorize("isAuthenticated()")
    @GetMapping("/recipes/{id}/user")
    public ResponseUserReactionDto showUserReactionRecipe(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable("id") Long reactedId) {
        log.info("Called 'showUserReactionRecipe");
        Long userId = getUserId(userDetails);
        return reactionService.getUserReaction(userId, reactedId, ReactedType.RECIPE);
    }

    @PreAuthorize("isAuthenticated() and !hasAnyRole('BANNED', 'REMOVED')")
    @PostMapping("/comments/{id}")
    public void addReactionComment(
            @PathVariable("id") Long reactedId,
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestBody RequestReactionDto requestDto) {
        log.info("Called 'addReactionComment");
        Long userId = getUserId(userDetails);
        reactionService.addReaction(userId, reactedId, ReactedType.COMMENT, requestDto);
    }

    @PreAuthorize("isAuthenticated() and !hasAnyRole('BANNED', 'REMOVED')")
    @PostMapping("/recipes/{id}")
    public void addReactionRecipe(
            @PathVariable("id") Long reactedId,
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestBody RequestReactionDto requestDto) {
        log.info("Called 'addReactionRecipe");
        Long userId = getUserId(userDetails);
        reactionService.addReaction(userId, reactedId, ReactedType.RECIPE, requestDto);
    }

    @PreAuthorize("isAuthenticated() and !hasAnyRole('BANNED', 'REMOVED')")
    @DeleteMapping("/comments/{id}")
    public void removeReactionComment(
            @PathVariable("id") Long reactedId,
            @AuthenticationPrincipal UserDetails userDetails) {
        log.info("Called 'removeReactionComment");
        Long userId = getUserId(userDetails);
        reactionService.removeReaction(userId, reactedId, ReactedType.COMMENT);
    }

    @PreAuthorize("isAuthenticated() and !hasAnyRole('BANNED', 'REMOVED')")
    @DeleteMapping("/recipes/{id}")
    public void removeReactionRecipe(
            @PathVariable("id") Long reactedId,
            @AuthenticationPrincipal UserDetails userDetails) {
        log.info("Called 'removeReactionRecipe");
        Long userId = getUserId(userDetails);
        reactionService.removeReaction(userId, reactedId, ReactedType.RECIPE);
    }

    private Long getUserId(UserDetails userDetails) {
        return Long.parseLong(userDetails.getUsername());
    }
}