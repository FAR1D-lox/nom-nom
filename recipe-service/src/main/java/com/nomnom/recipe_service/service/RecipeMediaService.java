package com.nomnom.recipe_service.service;

import com.nomnom.recipe_service.entity.RecipeEntity;
import com.nomnom.recipe_service.enums.RecipeStatus;
import com.nomnom.recipe_service.exception.RecipeNotFoundException;
import com.nomnom.recipe_service.repository.RecipeRepository;
import com.nomnom.recipe_service.repository.RemovedUserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.UUID;

import static java.nio.charset.StandardCharsets.US_ASCII;

@Service
@Slf4j
public class RecipeMediaService {

    private static final long MAX_PREVIEW_SIZE = 5 * 1024 * 1024;
    private static final long MAX_VIDEO_SIZE = 100 * 1024 * 1024;

    // PNG and JPEG start with these signatures. MP4 starts with an ftyp box.
    private static final byte[] PNG_SIGNATURE = HexFormat.of().parseHex("89504e470d0a1a0a");
    private static final byte[] JPEG_SIGNATURE = HexFormat.of().parseHex("ffd8ff");
    private static final byte[] MP4_BOX_TYPE = "ftyp".getBytes(US_ASCII);
    private static final int MP4_BOX_TYPE_OFFSET = 4;
    private static final int HEADER_BYTES_TO_READ = 12;

    private final Path directory;
    private final RecipeRepository recipes;
    private final RemovedUserRepository removedUsers;

    public RecipeMediaService(@Value("${app.media.directory}") String directory, RecipeRepository recipes,
                              RemovedUserRepository removedUsers) {
        this.directory = Path.of(directory).toAbsolutePath().normalize();
        this.recipes = recipes;
        this.removedUsers = removedUsers;
    }

    @Transactional
    public String uploadRecipeMedia(
            Long recipeId, Long userId, RecipeMediaKind mediaKind, MultipartFile file, boolean moderator
    ) {
        recipes.lockUser(userId);
        if (removedUsers.existsById(userId)) {
            throw new AccessDeniedException("User account is unavailable");
        }
        recipes.lockRecipe(recipeId);
        RecipeEntity recipe = findAvailableRecipe(recipeId);
        if (!recipe.getCreatorId().equals(userId)) {
            throw new AccessDeniedException("Only the author can upload recipe media");
        }

        if (recipe.getStatus() == RecipeStatus.BANNED && !moderator) {
            throw new RecipeNotFoundException("Recipe is unavailable");
        }
        String previousKey = getMediaObjectKey(recipe, mediaKind);
        Path saved = saveMediaFile(mediaKind, file);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    deleteMediaFile(saved);
                } else if (status == STATUS_COMMITTED && previousKey != null) {
                    deleteMediaFile(directory.resolve(previousKey));
                }
            }
        });

        String url = buildRecipeMediaUrl(recipeId, mediaKind);
        if (mediaKind == RecipeMediaKind.PREVIEW) {
            recipe.setPreviewObjectKey(saved.getFileName().toString());
            recipe.setPreviewUrl(url);
        } else {
            recipe.setVideoObjectKey(saved.getFileName().toString());
            recipe.setVideoUrl(url);
        }
        return url;
    }

    @Transactional(readOnly = true)
    public MediaFile getRecipeMedia(Long recipeId, boolean moderator, RecipeMediaKind mediaKind) {
        RecipeEntity recipe = findAvailableRecipe(recipeId);
        if (recipe.getStatus() == RecipeStatus.BANNED && !moderator) {
            throw new RecipeNotFoundException("Recipe is unavailable");
        }
        String key = getMediaObjectKey(recipe, mediaKind);
        String currentUrl = mediaKind == RecipeMediaKind.PREVIEW ? recipe.getPreviewUrl() : recipe.getVideoUrl();
        if (key == null || !buildRecipeMediaUrl(recipeId, mediaKind).equals(currentUrl)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Recipe media was not found");
        }

        Resource resource = new FileSystemResource(directory.resolve(key));
        if (!resource.isReadable()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Recipe media was not found");
        }
        MediaType type = key.endsWith(".png") ? MediaType.IMAGE_PNG
                : key.endsWith(".jpg") ? MediaType.IMAGE_JPEG : MediaType.parseMediaType("video/mp4");
        return new MediaFile(resource, type);
    }

    private Path saveMediaFile(RecipeMediaKind mediaKind, MultipartFile file) {
        long limit = mediaKind == RecipeMediaKind.PREVIEW ? MAX_PREVIEW_SIZE : MAX_VIDEO_SIZE;
        if (file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Media file is empty");
        }
        if (file.getSize() > limit) {
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE, "Media file is too large");
        }

        Path target = null;
        try {
            String extension;
            try (InputStream input = file.getInputStream()) {
                extension = getFileExtensionFromHeader(mediaKind, input.readNBytes(HEADER_BYTES_TO_READ));
            }
            Files.createDirectories(directory);
            target = directory.resolve(UUID.randomUUID() + extension);
            file.transferTo(target);
            return target;
        } catch (IOException exception) {
            if (target != null) {
                deleteMediaFile(target);
            }
            throw new UncheckedIOException("Could not store recipe media", exception);
        }
    }

    private String getFileExtensionFromHeader(RecipeMediaKind mediaKind, byte[] header) {
        if (mediaKind == RecipeMediaKind.PREVIEW) {
            if (hasFileSignature(header, 0, PNG_SIGNATURE)) {
                return ".png";
            }
            if (hasFileSignature(header, 0, JPEG_SIGNATURE)) {
                return ".jpg";
            }
        } else if (header.length == HEADER_BYTES_TO_READ && hasFileSignature(header, MP4_BOX_TYPE_OFFSET, MP4_BOX_TYPE)) {
            return ".mp4";
        }
        throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Unsupported recipe media format");
    }

    private boolean hasFileSignature(byte[] header, int offset, byte[] signature) {
        int end = offset + signature.length;
        return header.length >= end && Arrays.equals(header, offset, end, signature, 0, signature.length);
    }

    private RecipeEntity findAvailableRecipe(Long id) {
        return recipes.findByIdAndStatusNot(id, RecipeStatus.REMOVED)
                .orElseThrow(() -> new RecipeNotFoundException("Recipe is unavailable"));
    }

    private String getMediaObjectKey(RecipeEntity recipe, RecipeMediaKind mediaKind) {
        return mediaKind == RecipeMediaKind.PREVIEW ? recipe.getPreviewObjectKey() : recipe.getVideoObjectKey();
    }

    private String buildRecipeMediaUrl(Long recipeId, RecipeMediaKind mediaKind) {
        return "/recipes/media/" + recipeId + "/" + mediaKind.name();
    }

    private void deleteMediaFile(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException exception) {
            log.warn("Could not delete recipe media {}", path.getFileName(), exception);
        }
    }

    public enum RecipeMediaKind {
        PREVIEW,
        VIDEO
    }

    public record MediaFile(Resource resource, MediaType type) {
    }
}
