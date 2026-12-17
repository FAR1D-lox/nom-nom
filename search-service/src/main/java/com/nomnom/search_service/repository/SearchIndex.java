package com.nomnom.search_service.repository;

import com.nomnom.search_service.mapper.ResponseSearchUserDto;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Repository;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Repository
public class SearchIndex {

    private static final Map<String, Object> RECIPE_FIELDS = Map.of(
            "id", Map.of("type", "long"),
            "banned", Map.of("type", "boolean"),
            "title", Map.of("type", "search_as_you_type"),
            "ingredientIds", Map.of("type", "long"),
            "stockSearchable", Map.of("type", "boolean"),
            "requirements", Map.of("type", "nested", "properties", Map.of(
                    "key", Map.of("type", "keyword"),
                    "amount", Map.of("type", "long"))));
    private static final Map<String, Object> USER_FIELDS = Map.of(
            "id", Map.of("type", "long"),
            "username", Map.of("type", "search_as_you_type"),
            "visible", Map.of("type", "boolean"),
            "banned", Map.of("type", "boolean"));

    private final RestClient elasticsearchRestClient;
    private final String recipes;
    private final String users;

    public SearchIndex(
            RestClient elasticsearchRestClient,
            @Value("${app.elasticsearch.index-prefix:nom-nom}") String prefix) {
        this.elasticsearchRestClient = elasticsearchRestClient;
        this.recipes = prefix + "-recipes";
        this.users = prefix + "-users";
    }

    public List<Long> recipesByTitle(String title, int offset, int size) {
        return recipesByTitle(title, offset, size, false);
    }

    public List<Long> recipesByTitle(String title, int offset, int size, boolean canModerate) {
        return recipeIds(textQuery("title", title), offset, size, canModerate);
    }

    public List<Long> recipesByIngredients(List<Long> ingredientIds, int offset, int size) {
        return recipesByIngredients(ingredientIds, offset, size, false);
    }

    public List<Long> recipesByIngredients(List<Long> ingredientIds, int offset, int size, boolean canModerate) {
        return recipeIds(Map.of("bool", Map.of("filter", ingredientIds.stream()
                .map(ingredientId -> term("ingredientIds", ingredientId)).toList())), offset, size, canModerate);
    }

    public List<Long> recipesByStock(Map<String, Long> available, int offset, int size) {
        return recipesByStock(available, offset, size, false);
    }

    public List<Long> recipesByStock(Map<String, Long> available, int offset, int size, boolean canModerate) {
        // Исключит рецепт, если в нём есть ингредиент, которого нет в запасах.
        List<Map<String, Object>> sufficient = available.entrySet().stream()
                .map(entry -> Map.<String, Object>of("bool", Map.of("filter", List.of(
                        term("requirements.key", entry.getKey()),
                        Map.of("range", Map.of("requirements.amount", Map.of("lte", entry.getValue())))))))
                .toList();
        Map<String, Object> missing = Map.of("nested", Map.of(
                "path", "requirements",
                "query", Map.of("bool", Map.of("must_not", Map.of(
                        "bool", Map.of("should", sufficient, "minimum_should_match", 1))))));
        return recipeIds(Map.of("bool", Map.of(
                "filter", term("stockSearchable", true),
                "must_not", missing)), offset, size, canModerate);
    }

    public List<ResponseSearchUserDto> usersByName(String name, int offset, int size) {
        return usersByName(name, offset, size, null, false);
    }

    public List<ResponseSearchUserDto> usersByName(String name, int offset, int size, Long userId, boolean canModerate) {
        List<Map<String, Object>> filters = new ArrayList<>();
        filters.add(term("visible", true));
        if (!canModerate) {
            Map<String, Object> notBanned = Map.of("bool", Map.of("must_not", term("banned", true)));
            filters.add(userId == null ? notBanned : Map.of("bool", Map.of(
                    "should", List.of(notBanned, term("id", userId)), "minimum_should_match", 1)));
        }
        Map<String, Object> query = Map.of("bool", Map.of("must", textQuery("username", name), "filter", filters));
        return search(users, query, offset, size, List.of("username", "banned")).stream()
                .map(hit -> new ResponseSearchUserDto(id(hit), hit.path("_source").path("username").asString(),
                        hit.path("_source").path("banned").asBoolean(false) ? true : null))
                .toList();
    }

    public void indexRecipe(RecipeDocument recipe) {
        ensureIndex(recipes, RECIPE_FIELDS);
        elasticsearchRestClient.put().uri("/{index}/_doc/{id}", recipes, recipe.id())
                .contentType(MediaType.APPLICATION_JSON).body(recipe).retrieve().toBodilessEntity();
    }

    public void removeRecipe(long recipeId) {
        try {
            elasticsearchRestClient.delete().uri("/{index}/_doc/{id}", recipes, recipeId)
                    .retrieve().toBodilessEntity();
        } catch (HttpClientErrorException.NotFound ignored) {
            // A replayed removal can target a document that no longer exists.
        }
    }

    public void indexUser(long id, String username, long eventId) {
        indexUser(id, username, eventId, false);
    }

    public void indexUser(long id, String username, long eventId, boolean banned) {
        ensureIndex(users, USER_FIELDS);
        Map<String, Object> document = username == null
                ? Map.of("id", id, "visible", false)
                : Map.of("id", id, "visible", true, "username", username, "banned", banned);
        try {
            elasticsearchRestClient.put()
                    .uri("/{index}/_doc/{id}?version={version}&version_type=external_gte", users, id, eventId)
                    .contentType(MediaType.APPLICATION_JSON).body(document).retrieve().toBodilessEntity();
        } catch (HttpClientErrorException exception) {
            if (exception.getStatusCode() != HttpStatus.CONFLICT) {
                throw exception;
            }
        }
    }

    private List<Long> recipeIds(Map<String, Object> query, int offset, int size, boolean canModerate) {
        Map<String, Object> visibleRecipes = canModerate ? query : Map.of("bool",
                Map.of("must", query, "must_not", term("banned", true)));
        return search(recipes, visibleRecipes, offset, size, false).stream().map(this::id).toList();
    }

    private List<JsonNode> search(String index, Map<String, Object> query, int offset, int size, Object source) {
        try {
            JsonNode response = elasticsearchRestClient.post().uri("/{index}/_search", index)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("from", offset, "size", size, "query", query, "_source", source,
                            "sort", List.of("_score", Map.of("id", "asc"))))
                    .retrieve().body(JsonNode.class);
            List<JsonNode> hits = new ArrayList<>();
            response.path("hits").path("hits").forEach(hits::add);
            return hits;
        } catch (HttpClientErrorException.NotFound ignored) {
            return List.of();
        }
    }

    private void ensureIndex(String index, Map<String, Object> fields) {
        try {
            elasticsearchRestClient.head().uri("/{index}", index).retrieve().toBodilessEntity();
        } catch (HttpClientErrorException.NotFound ignored) {
            try {
                elasticsearchRestClient.put().uri("/{index}", index).contentType(MediaType.APPLICATION_JSON)
                        .body(Map.of("mappings", Map.of("properties", fields))).retrieve().toBodilessEntity();
            } catch (HttpClientErrorException.BadRequest exception) {
                JsonNode error = exception.getResponseBodyAs(JsonNode.class);
                if (error == null || !"resource_already_exists_exception".equals(error.path("error").path("type").asString())) {
                    throw exception;
                }
            }
        }
    }

    private Map<String, Object> textQuery(String field, String text) {
        return Map.of("multi_match",
                Map.of("query", text, "type", "bool_prefix", "operator", "and",
                "fields", List.of(field, field + "._2gram", field + "._3gram")));
    }

    private Map<String, Object> term(String field, Object value) {
        return Map.of("term", Map.of(field, value));
    }

    private long id(JsonNode hit) {
        return Long.parseLong(hit.path("_id").asString());
    }

    public record RecipeDocument(
            long id,
            String title,
            List<Long> ingredientIds,
            boolean stockSearchable, List<Requirement> requirements, boolean banned) {
        public RecipeDocument(long id, String title, List<Long> ingredientIds,
                              boolean stockSearchable, List<Requirement> requirements) {
            this(id, title, ingredientIds, stockSearchable, requirements, false);
        }
    }

    public record Requirement(
            String key,
            long amount) {
    }
}
