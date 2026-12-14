package com.nomnom.favorite_service;

import com.nomnom.favorite_service.entity.FavoriteEntityId;
import com.nomnom.favorite_service.grpc.RecipeClient;
import com.nomnom.favorite_service.kafka.FavoriteKafkaListener;
import com.nomnom.favorite_service.mapper.RequestAddFavoriteDto;
import com.nomnom.favorite_service.mapper.ResponseListFavoriteDto;
import com.nomnom.favorite_service.service.FavoriteLifecycleService;
import com.nomnom.favorite_service.service.FavoriteService;
import com.nomnom.recipe.grpc.RecipePreview;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@SpringBootTest(properties = "spring.kafka.listener.auto-startup=false")
@Transactional
class FavoriteLifecycleIntegrationTest {

    private static final FavoriteEntityId FAVORITE_ID = new FavoriteEntityId(3L, 12L);

    @Autowired
    private FavoriteService favorites;

    @Autowired
    private FavoriteKafkaListener listener;

    @Autowired
    private FavoriteLifecycleService lifecycle;

    @Autowired
    private EntityManager entityManager;

    @MockitoBean
    private RecipeClient recipeClient;

    @BeforeEach
    void setUp() {
        when(recipeClient.getRecipePreview(12L)).thenReturn(RecipePreview.newBuilder()
                .setTitle("Soup").setPreviewUrl("https://example.test/soup").build());
        when(recipeClient.getRecipePreview(99L)).thenReturn(RecipePreview.newBuilder().setTitle("Salad").build());
        favorites.addFavorite(new RequestAddFavoriteDto(12L), 3L);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void keepsTheFirstDeadlineAndRestoresOnlyAfterBothTargetsAreActive(boolean recipeFirst) {
        if (recipeFirst) {
            removeRecipe();
        } else {
            removeUser();
        }
        Instant firstDeletion = deletedAt();
        assertNotNull(firstDeletion);

        if (recipeFirst) {
            removeUser();
        } else {
            removeRecipe();
        }
        assertEquals(firstDeletion, deletedAt());
        assertTrue(favorites.getFavoriteList(3L, null, 40).isEmpty());

        if (recipeFirst) {
            restoreRecipe();
        } else {
            restoreUser();
        }
        assertEquals(firstDeletion, deletedAt());
        assertTrue(favorites.getFavoriteList(3L, null, 40).isEmpty());

        if (recipeFirst) {
            restoreUser();
        } else {
            restoreRecipe();
        }
        removeRecipe(); // A delayed duplicate must not undo the newer restoration.
        removeUser();
        favorites.addFavorite(new RequestAddFavoriteDto(99L), 3L);
        assertEquals(List.of(
                new ResponseListFavoriteDto(99L, "Salad", null),
                new ResponseListFavoriteDto(12L, "Soup", "https://example.test/soup")
        ), favorites.getFavoriteList(3L, null, 40));
        assertEquals(12L, favorites.getFavoriteList(3L, 99L, 40).getFirst().recipeId());

        favorites.removeFavorite(3L, 12L);
        assertEquals(0L, rowCount());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void purgesExpiredFavoritesEvenIfTheTargetsAreRestored(boolean restoreFirst) {
        removeRecipe();
        removeUser();
        entityManager.createQuery("update FavoriteEntity f set f.deletedAt = :expired where f.id = :id")
                .setParameter("expired", Instant.now().minus(15, ChronoUnit.DAYS))
                .setParameter("id", FAVORITE_ID)
                .executeUpdate();
        entityManager.clear();
        if (restoreFirst) {
            restoreRecipe();
            restoreUser();
            assertTrue(favorites.getFavoriteList(3L, null, 40).isEmpty());
        }
        lifecycle.purgeExpired();
        assertEquals(0L, rowCount());
    }

    @Test
    void usesTheEarlierDeletionTimeWhenKafkaDeliversItSecond() {
        Instant firstDeletion = Instant.now().minus(2, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
        removeRecipe();
        listener.userRemoved("""
                {"userId":3,"deletionId":1,"occurredAt":"%s"}
                """.formatted(firstDeletion));

        assertEquals(firstDeletion, deletedAt());
    }

    private void removeRecipe() {
        listener.recipeRemoved("{\"recipeId\":12,\"eventId\":1}");
    }

    private void restoreRecipe() {
        listener.recipeRestored("{\"recipeId\":12,\"eventId\":2}");
    }

    private void removeUser() {
        listener.userRemoved("{\"userId\":3,\"deletionId\":1}");
    }

    private void restoreUser() {
        listener.userRestored("{\"userId\":3,\"deletionId\":1}");
    }

    private Instant deletedAt() {
        return entityManager.createQuery("select f.deletedAt from FavoriteEntity f where f.id = :id", Instant.class)
                .setParameter("id", FAVORITE_ID)
                .getSingleResult();
    }

    private long rowCount() {
        return entityManager.createQuery("select count(f) from FavoriteEntity f where f.id = :id", Long.class)
                .setParameter("id", FAVORITE_ID)
                .getSingleResult();
    }
}
