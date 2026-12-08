package com.signalx.incidentservice.client;

import com.signalx.incidentservice.model.Incident;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Component
public class AlertServiceClient {

    private final RestClient restClient;

    public AlertServiceClient(
            @Value("${signalx.alert-service.base-url:http://localhost:8082}") String baseUrl) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(2));
        requestFactory.setReadTimeout(Duration.ofSeconds(10));
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();
    }

    public SeverityAssessmentResponse assessSeverity(Incident incident) {
        SeverityAssessmentRequest request = new SeverityAssessmentRequest(
                incident.getId(),
                incident.getType(),
                incident.getLocation(),
                incident.getDescription());

        return restClient.post()
                .uri("/api/alerts/assess-severity")
                .body(request)
                .retrieve()
                .body(SeverityAssessmentResponse.class);
    }

    public record SeverityAssessmentRequest(
            Long incidentId, String type, String location, String description) {
    }

    public record SeverityAssessmentResponse(Long incidentId, String severity) {
    }
}
