package com.nomnom.comment_service.controller;

import com.nomnom.comment_service.mapper.RequestAddCommentDto;
import com.nomnom.comment_service.mapper.RequestEditCommentDto;
import com.nomnom.comment_service.mapper.ResponseCommentDto;
import com.nomnom.comment_service.service.CommentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "40") int size) {
        log.info("Called 'showParentCommentsByRecipe'");
        return commentService.getParentCommentsByRecipe(recipeId, page, size);
    }

    @GetMapping("/show/{recipeId}/parent/{parentId}")
    public List<ResponseCommentDto> showChildCommentsByRecipeAndParent(
            @PathVariable("recipeId") Long recipeId,
            @PathVariable("parentId") Long parentId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "40") int size
    ) {
        log.info("Called 'showChildCommentsByRecipeAndParent'");
        return commentService.getChildCommentsByRecipeAndParent(
                recipeId, parentId, page, size);
    }

    @PostMapping("/add/{recipeId}")
    public ResponseCommentDto addComment(
            @PathVariable("recipeId") Long recipeId,
            @RequestBody RequestAddCommentDto addDto
    ) {
        log.info("Called 'AddComment'");
        return commentService.addComment(recipeId, addDto);
    }

    @PatchMapping("/edit/{recipeId}/{commentId}")
    public ResponseCommentDto editComment(
            @PathVariable("recipeId") Long recipeId,
            @PathVariable("commentId") Long commentId,
            @RequestBody RequestEditCommentDto editDto
    ) {
        log.info("Called 'editComment'");
        return commentService.editComment(recipeId, commentId, editDto);
    }

    @DeleteMapping("remove/{recipeId}/{commentId}")
    public void removeComment(
            @PathVariable("recipeId") Long recipeId,
            @PathVariable("commentId") Long commentId
    ) {
        log.info("Called 'removeComment'");
        commentService.removeComment(recipeId, commentId);
    }
}
