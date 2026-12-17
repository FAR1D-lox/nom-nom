package com.nomnom.complaint_service.client;

import com.nomnom.complaint_service.enums.ComplaintType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.time.Duration;

@Component
public class ComplaintTargetClient {

    private final RestClient restClient;
    private final String recipeServiceUrl;
    private final String commentServiceUrl;

    public ComplaintTargetClient(
            @Value("${app.complaints.recipe-service-url}") String recipeServiceUrl,
            @Value("${app.complaints.comment-service-url}") String commentServiceUrl
    ) {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofSeconds(2));
        this.restClient = RestClient.builder().requestFactory(requestFactory).build();
        this.recipeServiceUrl = recipeServiceUrl;
        this.commentServiceUrl = commentServiceUrl;
    }

    public Long findComplaintRecipeId(ComplaintType type, Long targetId) {
        String targetUrl = switch (type) {
            case BAD_RECIPE, RECIPE_STOLEN -> recipeServiceUrl + "/internal/complaint-targets/recipes/{id}";
            case BAD_COMMENT -> commentServiceUrl + "/internal/complaint-targets/comments/{id}";
        };
        try {
            var response = restClient.head().uri(targetUrl, targetId).retrieve().toBodilessEntity();
            if (response.getStatusCode() != HttpStatus.NO_CONTENT) {
                throw new RestClientException("Unexpected response from the complaint target service");
            }
            if (type != ComplaintType.BAD_COMMENT) {
                return targetId;
            }
            String recipeId = response.getHeaders().getFirst("X-Recipe-Id");
            try {
                long id = Long.parseLong(recipeId);
                if (id > 0) {
                    return id;
                }
            } catch (NumberFormatException exception) {
                throw new RestClientException("Invalid recipe ID from the comment service", exception);
            }
            throw new RestClientException("Invalid recipe ID from the comment service");
        } catch (HttpClientErrorException.NotFound exception) {
            return null;
        }
    }
}
