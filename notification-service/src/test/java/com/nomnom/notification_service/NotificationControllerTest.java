package com.nomnom.notification_service;

import com.nomnom.notification_service.controller.NotificationController;

import com.nomnom.notification_service.enums.NotificationType;
import com.nomnom.notification_service.exception.InvalidNotificationPageException;
import com.nomnom.notification_service.mapper.ResponseNotificationDto;
import com.nomnom.notification_service.service.NotificationService;
import com.nomnom.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(NotificationController.class)
@Import(SecurityConfig.class)
class NotificationControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private NotificationService service;

    @Test
    void defaultsToTheFirstPageForTheAuthenticatedUser() throws Exception {
        when(service.getNotifications(3L, null, 40)).thenReturn(List.of(
                new ResponseNotificationDto(8L, "Update", false, NotificationType.RECIPE_LIKE, 12L, Instant.EPOCH)));

        mvc.perform(get("/notifications/all").header("X-User-Id", "3").header("X-User-Role", "DEFAULT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(8))
                .andExpect(jsonPath("$[0].type").value("RECIPE_LIKE"))
                .andExpect(jsonPath("$[0].isRead").value(false));

        verify(service).getNotifications(3L, null, 40);
    }

    @Test
    void passesTheCursorAndSizeFromTheRequest() throws Exception {
        mvc.perform(get("/notifications/all").header("X-User-Id", "3").header("X-User-Role", "DEFAULT")
                        .param("cursor", "8").param("size", "2"))
                .andExpect(status().isOk());

        verify(service).getNotifications(3L, 8L, 2);
    }

    @Test
    void returnsStructuredBadRequestForAnInvalidPageSize() throws Exception {
        when(service.getNotifications(3L, null, 101))
                .thenThrow(new InvalidNotificationPageException("Size must be between 1 and 100"));

        mvc.perform(get("/notifications/all").header("X-User-Id", "3").header("X-User-Role", "DEFAULT")
                        .param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("Size must be between 1 and 100"));
    }

    @Test
    void forbidsAnonymousAccess() throws Exception {
        mvc.perform(get("/notifications/all"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(service);
    }
}
