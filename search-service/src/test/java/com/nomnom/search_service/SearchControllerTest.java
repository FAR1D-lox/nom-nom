package com.nomnom.search_service;

import com.nomnom.UnitOfAccount;
import com.nomnom.search_service.controller.SearchController;
import com.nomnom.search_service.exception.GlobalExceptionHandler;
import com.nomnom.search_service.exception.InvalidSearchPageException;
import com.nomnom.search_service.mapper.RequestSearchRecipeIngredientDto;
import com.nomnom.search_service.mapper.ResponseSearchIngredientDto;
import com.nomnom.search_service.mapper.ResponseSearchRecipeDto;
import com.nomnom.search_service.mapper.ResponseSearchUserDto;
import com.nomnom.search_service.service.SearchService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class SearchControllerTest {

    @Mock
    private SearchService service;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new SearchController(service))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @Test
    void searchesByTitleWithDefaultPagination() throws Exception {
        when(service.getRecipesByTitle("Soup", 0, 40)).thenReturn(
                List.of(new ResponseSearchRecipeDto(3L, "Soup", "/soup", List.of())));

        mvc.perform(get("/search/recipes/by-title").param("title", "Soup"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].recipeId").value(3))
                .andExpect(jsonPath("$[0].title").value("Soup"));
    }

    @Test
    void searchesIngredientsByTitle() throws Exception {
        when(service.getIngredientsByTitle("milk", 2, 5)).thenReturn(
                List.of(new ResponseSearchIngredientDto(7L, null, null, "Oat milk", null, null)));

        mvc.perform(get("/search/ingredients/by-title")
                        .param("title", "milk").param("page", "2").param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(7))
                .andExpect(jsonPath("$[0].title").value("Oat milk"));
    }

    @Test
    void readsTheIngredientIdFromThePath() throws Exception {
        mvc.perform(get("/search/recipes/by-ingredient/7")).andExpect(status().isOk());

        verify(service).getRecipesByIngredient(7L, 0, 20);
    }

    @Test
    void readsAllSelectedIngredientsAndTheRequestedPage() throws Exception {
        mvc.perform(get("/search/recipes/by-ingredients")
                        .queryParam("ingredientIds", "7", "12").queryParam("offset", "10").queryParam("size", "5"))
                .andExpect(status().isOk());

        verify(service).getRecipesByIngredients(List.of(7L, 12L), 10, 5);
    }

    @Test
    void readsNormalizedStockInputsFromTheJsonBody() throws Exception {
        mvc.perform(post("/search/recipes/by-stock").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [{"ingredientId":7,"quantity":0.25,"unitOfAccount":"LITER"}]
                                """))
                .andExpect(status().isOk());

        verify(service).getRecipesByAvailableIngredients(
                List.of(new RequestSearchRecipeIngredientDto(7L, new BigDecimal("0.25"), UnitOfAccount.LITER)), 0, 40);
    }

    @Test
    void returnsUserSearchResults() throws Exception {
        when(service.getUsersByName("Ali", 4, 10)).thenReturn(List.of(new ResponseSearchUserDto(7L, "Alice")));

        mvc.perform(get("/search/users/by-name").param("name", "Ali").param("offset", "4").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userId").value(7))
                .andExpect(jsonPath("$[0].username").value("Alice"));
    }

    @Test
    void rejectsAMissingTitleBeforeCallingTheService() throws Exception {
        mvc.perform(get("/search/recipes/by-title")).andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @Test
    void exposesPageValidationErrorsAsBadRequests() throws Exception {
        when(service.getRecipesByTitle("Soup", 0, 101))
                .thenThrow(new InvalidSearchPageException("Size must be between 1 and 100"));

        mvc.perform(get("/search/recipes/by-title").param("title", "Soup").param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Size must be between 1 and 100"));
    }
}
