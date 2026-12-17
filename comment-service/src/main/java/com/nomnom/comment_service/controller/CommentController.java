package com.nomnom.comment_service.controller;

import com.nomnom.comment_service.mapper.RequestAddCommentDto;
import com.nomnom.comment_service.mapper.RequestEditCommentDto;
import com.nomnom.comment_service.mapper.ResponseCommentDto;
import com.nomnom.comment_service.service.CommentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@Slf4j
@RequestMapping("/comments")
@RequiredArgsConstructor
public class CommentController {

    private final CommentService commentService;

    @GetMapping("/show/{recipeId}")
    public List<ResponseCommentDto> showParentCommentsByRecipe(
            @PathVariable("recipeId") Long recipeId,
            @RequestParam(required = false) Long cursor,
            @RequestParam(defaultValue = "40") int size) {
        log.info("Called 'showParentCommentsByRecipe'");
        return commentService.getParentCommentsByRecipe(recipeId, cursor, size);
    }

    @GetMapping("/show/{recipeId}/parent/{parentId}")
    public List<ResponseCommentDto> showChildCommentsByRecipeAndParent(
            @PathVariable("recipeId") Long recipeId,
            @PathVariable("parentId") Long parentId,
            @RequestParam(required = false) Long cursor,
            @RequestParam(defaultValue = "40") int size
    ) {
        log.info("Called 'showChildCommentsByRecipeAndParent'");
        return commentService.getChildCommentsByRecipeAndParent(
                recipeId, parentId, cursor, size);
    }

    @PreAuthorize("isAuthenticated() and !hasAnyRole('BANNED', 'REMOVED')")
    @PostMapping("/add/{recipeId}")
    public ResponseCommentDto addComment(
            @PathVariable("recipeId") Long recipeId,
            @Valid @RequestBody RequestAddCommentDto addDto,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        log.info("Called 'AddComment'");
        Long userId = Long.parseLong(userDetails.getUsername());
        return commentService.addComment(userId, recipeId, addDto);
    }

    @PreAuthorize("isAuthenticated() and !hasAnyRole('BANNED', 'REMOVED')")
    @PatchMapping("/edit/{recipeId}/{commentId}")
    public ResponseCommentDto editComment(
            @PathVariable("recipeId") Long recipeId,
            @PathVariable("commentId") Long commentId,
            @Valid @RequestBody RequestEditCommentDto editDto,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        log.info("Called 'editComment'");
        Long userId = Long.parseLong(userDetails.getUsername());
        return commentService.editComment(userId, recipeId, commentId, editDto);
    }

    @PreAuthorize("isAuthenticated() and !hasAnyRole('BANNED', 'REMOVED')")
    @DeleteMapping("/remove/{recipeId}/{commentId}")
    public void removeComment(
            @PathVariable("recipeId") Long recipeId,
            @PathVariable("commentId") Long commentId,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        log.info("Called 'removeComment'");
        Long userId = Long.parseLong(userDetails.getUsername());
        commentService.removeComment(userId, recipeId, commentId);
    }
}
