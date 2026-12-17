package com.nomnom.ingredient_service.service;

import com.nomnom.ingredient_service.repository.IngredientRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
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

@Service
@Slf4j
public class IngredientImageService {

    private static final String IMAGE_URL_PREFIX = "/ingredients/images/";
    private static final long MAX_IMAGE_SIZE = 5 * 1024 * 1024;
    private static final byte[] PNG_SIGNATURE = HexFormat.of().parseHex("89504e470d0a1a0a");
    private static final byte[] JPEG_SIGNATURE = HexFormat.of().parseHex("ffd8ff");

    private final IngredientRepository ingredientRepository;
    private final Path directory;

    public IngredientImageService(
            IngredientRepository ingredientRepository,
            @Value("${app.ingredient-images.directory}") String directory
    ) {
        this.ingredientRepository = ingredientRepository;
        this.directory = Path.of(directory).toAbsolutePath().normalize();
    }

    public String storeImage(MultipartFile file) {
        if (file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ingredient image is required");
        }
        if (file.getSize() > MAX_IMAGE_SIZE) {
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE, "Ingredient image is too large");
        }

        UUID imageId = UUID.randomUUID();
        Path imagePath = directory.resolve(imageId.toString());
        try {
            try (InputStream input = file.getInputStream()) {
                getImageMediaType(input);
            }
            Files.createDirectories(directory);
            file.transferTo(imagePath);
            return IMAGE_URL_PREFIX + imageId;
        } catch (IOException exception) {
            deleteImage(IMAGE_URL_PREFIX + imageId);
            throw new UncheckedIOException("Could not store ingredient image", exception);
        }
    }

    public IngredientImage getImage(UUID imageId) {
        Path imagePath = directory.resolve(imageId.toString());
        if (!ingredientRepository.existsByPreviewUrl(IMAGE_URL_PREFIX + imageId) || !Files.isRegularFile(imagePath)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Ingredient image was not found");
        }
        try (InputStream input = Files.newInputStream(imagePath)) {
            return new IngredientImage(new FileSystemResource(imagePath), getImageMediaType(input));
        } catch (IOException exception) {
            throw new UncheckedIOException("Could not read ingredient image", exception);
        }
    }

    public void deleteImage(String previewUrl) {
        try {
            Files.deleteIfExists(directory.resolve(previewUrl.substring(IMAGE_URL_PREFIX.length())));
        } catch (IOException exception) {
            log.warn("Could not delete ingredient image {}", previewUrl, exception);
        }
    }

    private MediaType getImageMediaType(InputStream input) throws IOException {
        byte[] header = input.readNBytes(PNG_SIGNATURE.length);
        if (Arrays.equals(header, PNG_SIGNATURE)) {
            return MediaType.IMAGE_PNG;
        }
        if (header.length >= JPEG_SIGNATURE.length
                && Arrays.equals(header, 0, JPEG_SIGNATURE.length, JPEG_SIGNATURE, 0, JPEG_SIGNATURE.length)) {
            return MediaType.IMAGE_JPEG;
        }
        throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Ingredient image must be PNG or JPEG");
    }

    public record IngredientImage(Resource resource, MediaType mediaType) {
    }
}
