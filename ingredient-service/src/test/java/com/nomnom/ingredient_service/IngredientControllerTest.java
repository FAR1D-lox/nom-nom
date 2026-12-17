package com.nomnom.ingredient_service;

import com.nomnom.ingredient_service.mapper.RequestAddIngredientDto;
import com.nomnom.ingredient_service.mapper.RequestEditIngredientDto;
import com.nomnom.ingredient_service.mapper.ResponseIngredientDto;
import com.nomnom.security.SecurityConfig;
import com.nomnom.ingredient_service.service.IngredientService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import com.nomnom.ingredient_service.service.IngredientImageService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest
@Import(SecurityConfig.class)
public class IngredientControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IngredientImageService imageService;

    private final MockMultipartFile file = new MockMultipartFile("file", "image.png", "image/png", new byte[]{1});

    @MockitoBean
    private IngredientService ingredientService;

    private ResponseIngredientDto responseDto;

    @BeforeEach
    void setUp() {
        responseDto = new ResponseIngredientDto(
                1L,
                Instant.now(),
                Instant.now(),
                "ing1",
                "",
                "https://"
        );
    }

    @Test
    void showIngredient_ShouldReturnIngredient() throws Exception {
        when(ingredientService.getIngredient(1L)).thenReturn(responseDto);

        mockMvc.perform(get("/ingredients/show/1"))
                .andExpect(status().isOk());
        verify(ingredientService).getIngredient(1L);
    }

    @Test
    void editIngredient_ShouldReturnIngredient_WhenAdmin() throws Exception {
        RequestEditIngredientDto editDto = new RequestEditIngredientDto("ha", "hahaha", null);
        when(ingredientService.editIngredient(1L, editDto)).thenReturn(responseDto);

        mockMvc.perform(multipart(HttpMethod.PATCH, "/ingredients/edit/1")
                .header("X-User-Id", "1")
                .header("X-User-Role", "ADMIN")
                .param("title", "ha").param("description", "hahaha"))
                .andExpect(status().isOk());
        verify(ingredientService).editIngredient(1L, editDto);
    }

    @Test
    void editIngredient_ShouldReturnException_WhenNotAdmin() throws Exception {
        RequestEditIngredientDto editDto = new RequestEditIngredientDto("ha", "hahaha", null);

        mockMvc.perform(multipart(HttpMethod.PATCH, "/ingredients/edit/1")
                        .header("X-User-Id", "1")
                        .header("X-User-Role", "DEFAULT")
                        .param("title", "ha").param("description", "hahaha"))
                .andExpect(status().isForbidden());
    }

    @Test
    void addIngredient_ShouldReturnIngredient_WhenAdmin() throws Exception {
        RequestAddIngredientDto addDto = new RequestAddIngredientDto("ha", "hahaha", "http://");
        when(imageService.storeImage(file)).thenReturn(addDto.previewUrl());
        when(ingredientService.addIngredient(addDto)).thenReturn(responseDto);

        mockMvc.perform(multipart("/ingredients/add").file(file)
                .header("X-User-Id", "1")
                .header("X-User-Role", "ADMIN")
                .param("title", "ha").param("description", "hahaha"))
                .andExpect(status().isOk());
        verify(ingredientService).addIngredient(addDto);
    }

    @Test
    void addIngredient_ShouldReturnException_WhenNotAdmin() throws Exception {
        RequestAddIngredientDto addDto = new RequestAddIngredientDto("ha", "hahaha", "http://");

        mockMvc.perform(multipart("/ingredients/add").file(file)
                        .header("X-User-Id", "1")
                        .header("X-User-Role", "DEFAULT")
                        .param("title", "ha").param("description", "hahaha"))
                .andExpect(status().isForbidden());
    }

    @Test
    void deleteIngredient_ShouldReturnOk_WhenAdmin() throws Exception {
        mockMvc.perform(delete("/ingredients/remove/1")
                        .header("X-User-Id", "1")
                        .header("X-User-Role", "ADMIN"))
                .andExpect(status().isOk());
        verify(ingredientService).removeIngredient(1L);
    }

    @Test
    void deleteIngredient_ShouldReturnException_WhenNotAdmin() throws Exception {
        mockMvc.perform(delete("/ingredients/remove/1")
                        .header("X-User-Id", "1")
                        .header("X-User-Role", "DEFAULT"))
                .andExpect(status().isForbidden());
    }

}
