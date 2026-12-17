package com.nomnom.search_service;

import com.nomnom.search_service.mapper.ResponseSearchUserDto;
import com.nomnom.search_service.repository.SearchIndex;
import com.nomnom.search_service.repository.SearchIndex.RecipeDocument;
import com.nomnom.search_service.repository.SearchIndex.Requirement;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class SearchIndexTest {

    private static final String BASE_URL = "http://search.test";
    private static final String RECIPES = BASE_URL + "/test-recipes";
    private static final String USERS = BASE_URL + "/test-users";
    private static final RecipeDocument RECIPE = new RecipeDocument(
            7, "Soup", List.of(10L), true, List.of(new Requirement("10:mass", 500L)));
    private static final String RECIPE_HITS = """
            {"hits":{"hits":[{"_id":"7"},{"_id":"2"}]}}
            """;

    private final RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final SearchIndex index = new SearchIndex(builder.build(), "test");

    @AfterEach
    void verifyRequests() {
        server.verify();
    }

    @Test
    void searchesRecipeTitlesByPrefixAndReadsOnlyIdsInHitOrder() {
        server.expect(requestTo(RECIPES + "/_search"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        {
                          "from": 2, "size": 20, "_source": false,
                          "sort": ["_score", {"id":"asc"}],
                          "query":{"bool":{
                            "must":{"multi_match":{
                              "query":"tom soup", "type":"bool_prefix", "operator":"and",
                              "fields":["title","title._2gram","title._3gram"]
                            }},
                            "must_not":{"term":{"banned":true}}
                          }}
                        }
                        """))
                .andRespond(withSuccess(RECIPE_HITS, MediaType.APPLICATION_JSON));

        assertEquals(List.of(7L, 2L), index.recipesByTitle("tom soup", 2, 20));
    }

    @Test
    void requiresAllSelectedIngredientIds() {
        server.expect(requestTo(RECIPES + "/_search"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        {"query":{"bool":{"must":{"bool":{"filter":[{"term":{"ingredientIds":10}},{"term":{"ingredientIds":20}}]}},
                          "must_not":{"term":{"banned":true}}}}}
                        """))
                .andRespond(withSuccess(RECIPE_HITS, MediaType.APPLICATION_JSON));

        assertEquals(List.of(7L, 2L), index.recipesByIngredients(List.of(10L, 20L), 0, 40));
    }

    @Test
    void excludesRecipesWithAnyNestedRequirementThatStockCannotSatisfy() {
        server.expect(requestTo(RECIPES + "/_search"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        {
                          "query":{"bool":{"must":{"bool":{
                            "filter":{"term":{"stockSearchable":true}},
                            "must_not":{"nested":{
                              "path":"requirements",
                              "query":{"bool":{"must_not":{"bool":{
                                "minimum_should_match":1,
                                "should":[{"bool":{"filter":[
                                  {"term":{"requirements.key":"10:mass"}},
                                  {"range":{"requirements.amount":{"lte":500}}}
                                ]}}]
                              }}}}
                            }}
                          }},"must_not":{"term":{"banned":true}}}}
                        }
                        """))
                .andRespond(withSuccess(RECIPE_HITS, MediaType.APPLICATION_JSON));

        assertEquals(List.of(7L, 2L), index.recipesByStock(Map.of("10:mass", 500L), 0, 40));
    }

    @Test
    void returnsOnlyVisibleUsersAndReadsTheirNames() {
        server.expect(requestTo(USERS + "/_search"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        {
                          "_source":["username","banned"],
                          "query":{"bool":{
                            "must":{"multi_match":{
                              "query":"ali", "type":"bool_prefix", "operator":"and",
                              "fields":["username","username._2gram","username._3gram"]
                            }},
                            "filter":[{"term":{"visible":true}},{"bool":{"must_not":{"term":{"banned":true}}}}]
                          }}
                        }
                        """))
                .andRespond(withSuccess("""
                        {"hits":{"hits":[{"_id":"9","_source":{"username":"Alice"}}]}}
                        """, MediaType.APPLICATION_JSON));

        assertEquals(List.of(new ResponseSearchUserDto(9L, "Alice")), index.usersByName("ali", 0, 40));
    }

    @Test
    void returnsAnEmptyResultBeforeTheIndexExists() {
        server.expect(requestTo(RECIPES + "/_search"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertEquals(List.of(), index.recipesByTitle("Soup", 0, 40));
    }

    @Test
    void createsTheRecipeIndexWithNestedRequirementsBeforeIndexingTheFirstDocument() {
        expectHead(RECIPES, HttpStatus.NOT_FOUND);
        server.expect(requestTo(RECIPES))
                .andExpect(method(HttpMethod.PUT))
                .andExpect(jsonPath("$.mappings.properties.title.type").value("search_as_you_type"))
                .andExpect(jsonPath("$.mappings.properties.requirements.type").value("nested"))
                .andExpect(jsonPath("$.mappings.properties.requirements.properties.amount.type").value("long"))
                .andRespond(withSuccess());
        expectRecipeWrite();

        index.indexRecipe(RECIPE);
    }

    @Test
    void continuesIndexingIfAnotherWriterCreatedTheIndex() {
        expectHead(RECIPES, HttpStatus.NOT_FOUND);
        server.expect(requestTo(RECIPES))
                .andExpect(method(HttpMethod.PUT))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST).contentType(MediaType.APPLICATION_JSON)
                        .body("""
                                {"error":{"type":"resource_already_exists_exception"}}
                                """));
        expectRecipeWrite();

        index.indexRecipe(RECIPE);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = "{\"error\":{\"type\":\"mapper_parsing_exception\"}}")
    void propagatesIndexCreationFailuresOtherThanTheIndexAlreadyExisting(String responseBody) {
        expectHead(RECIPES, HttpStatus.NOT_FOUND);
        var response = withStatus(HttpStatus.BAD_REQUEST);
        if (responseBody != null) {
            response.contentType(MediaType.APPLICATION_JSON).body(responseBody);
        }
        server.expect(requestTo(RECIPES)).andExpect(method(HttpMethod.PUT)).andRespond(response);

        assertThrows(HttpClientErrorException.BadRequest.class, () -> index.indexRecipe(RECIPE));
    }

    @ParameterizedTest
    @ValueSource(ints = {200, 404})
    void removesARecipeAndToleratesAnAlreadyAbsentDocument(int status) {
        server.expect(requestTo(RECIPES + "/_doc/7"))
                .andExpect(method(HttpMethod.DELETE))
                .andRespond(withStatus(HttpStatus.valueOf(status)));

        index.removeRecipe(7L);
    }

    @Test
    void indexesAVisibleUserWithTheExternalEventVersion() {
        expectHead(USERS, HttpStatus.OK);
        server.expect(requestTo(USERS + "/_doc/9?version=21&version_type=external_gte"))
                .andExpect(method(HttpMethod.PUT))
                .andExpect(content().json("""
                        {"id":9,"visible":true,"username":"Alice"}
                        """))
                .andRespond(withSuccess());

        index.indexUser(9L, "Alice", 21L);
    }

    @Test
    void writesAnInvisibleUserDocumentAndToleratesAStaleEvent() {
        expectHead(USERS, HttpStatus.OK);
        server.expect(requestTo(USERS + "/_doc/9?version=20&version_type=external_gte"))
                .andExpect(method(HttpMethod.PUT))
                .andExpect(content().json("""
                        {"id":9,"visible":false}
                        """))
                .andRespond(withStatus(HttpStatus.CONFLICT));

        index.indexUser(9L, null, 20L);
    }

    @Test
    void propagatesUserIndexingFailuresOtherThanVersionConflicts() {
        expectHead(USERS, HttpStatus.OK);
        server.expect(requestTo(USERS + "/_doc/9?version=21&version_type=external_gte"))
                .andExpect(method(HttpMethod.PUT))
                .andRespond(withStatus(HttpStatus.FORBIDDEN));

        assertThrows(HttpClientErrorException.Forbidden.class, () -> index.indexUser(9L, "Alice", 21L));
    }

    private void expectHead(String url, HttpStatus status) {
        server.expect(requestTo(url)).andExpect(method(HttpMethod.HEAD)).andRespond(withStatus(status));
    }

    private void expectRecipeWrite() {
        server.expect(requestTo(RECIPES + "/_doc/7"))
                .andExpect(method(HttpMethod.PUT))
                .andExpect(content().json("""
                        {"id":7,"title":"Soup","ingredientIds":[10],"stockSearchable":true,
                         "requirements":[{"key":"10:mass","amount":500}]}
                        """))
                .andRespond(withSuccess());
    }
}
