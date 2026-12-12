package com.nomnom.favorite_service.service;

import com.nomnom.favorite_service.mapper.RequestAddFavoriteDto;
import com.nomnom.favorite_service.mapper.ResponseListFavoriteDto;

import java.util.List;

public interface FavoriteService {

    List<ResponseListFavoriteDto> getFavoriteList(Long userId, Long cursor, int size);

    void addFavorite(RequestAddFavoriteDto addDto, Long userId);

    void removeFavorite(Long userId, Long recipeId);

}
