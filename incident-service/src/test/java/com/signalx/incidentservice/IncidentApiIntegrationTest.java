package com.signalx.incidentservice;

import com.signalx.incidentservice.client.AlertServiceClient;
import com.signalx.incidentservice.model.Incident;
import com.signalx.incidentservice.repository.IncidentRepository;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class IncidentApiIntegrationTest {

    private static final String BASE_PATH = "/api/incidents";
    private static final Pattern ID_PATTERN = Pattern.compile("\"id\"\\s*:\\s*(\\d+)");

    @LocalServerPort
    private int port;

    @Autowired
    private IncidentRepository incidentRepository;

    @MockitoBean
    private AlertServiceClient alertServiceClient;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    @BeforeEach
    void clearIncidents() {
        incidentRepository.deleteAll();
        when(alertServiceClient.assessSeverity(any()))
                .thenAnswer(invocation -> {
                    Incident incident = invocation.getArgument(0);
                    return new AlertServiceClient.SeverityAssessmentResponse(
                            incident.getId(), "HIGH");
                });
    }

    @Test
    void createsAndRetrievesIncidents() throws IOException, InterruptedException {
        HttpResponse<String> created = send("POST", BASE_PATH, incidentJson("Flood"));

        assertEquals(201, created.statusCode());
        assertTrue(created.body().contains("\"status\":\"REPORTED\""));
        assertTrue(created.body().contains("\"type\":\"Flood\""));

        String id = incidentId(created.body());
        HttpResponse<String> retrieved = send("GET", BASE_PATH + "/" + id, null);
        HttpResponse<String> allIncidents = send("GET", BASE_PATH, null);

        assertEquals(200, retrieved.statusCode());
        assertTrue(retrieved.body().contains("\"type\":\"Flood\""));
        assertEquals(200, allIncidents.statusCode());
        assertTrue(allIncidents.body().contains("\"type\":\"Flood\""));
    }

    @Test
    void updatesAndDeletesIncidents() throws IOException, InterruptedException {
        String id = incidentId(send("POST", BASE_PATH, incidentJson("Flood")).body());

        HttpResponse<String> updated = send(
                "PUT", BASE_PATH + "/" + id, incidentJson("Earthquake"));
        assertEquals(200, updated.statusCode());
        assertTrue(updated.body().contains("\"type\":\"Earthquake\""));

        HttpResponse<String> deleted = send("DELETE", BASE_PATH + "/" + id, null);
        assertEquals(204, deleted.statusCode());

        HttpResponse<String> missing = send("GET", BASE_PATH + "/" + id, null);
        assertEquals(404, missing.statusCode());
        assertTrue(missing.body().contains("Incident with ID " + id + " was not found"));
    }

    @Test
    void rejectsIncidentsWithMissingRequiredFields() throws IOException, InterruptedException {
        HttpResponse<String> response = send(
                "POST", BASE_PATH, "{\"location\":\"Riverside\"}");

        assertEquals(400, response.statusCode());
    }

    private HttpResponse<String> send(String method, String path, String json)
            throws IOException, InterruptedException {
        HttpRequest.Builder request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + path));

        if (json == null) {
            request.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            request.header("Content-Type", "application/json")
                    .method(method, HttpRequest.BodyPublishers.ofString(json));
        }

        return httpClient.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private String incidentJson(String type) {
        return "{\"type\":\"" + type
                + "\",\"location\":\"Riverside\",\"description\":\"Heavy rainfall\","
                + "\"severity\":\"HIGH\"}";
    }

    private String incidentId(String responseBody) {
        Matcher matcher = ID_PATTERN.matcher(responseBody);
        if (!matcher.find()) {
            throw new AssertionError("Response did not contain an incident ID: " + responseBody);
        }
        return matcher.group(1);
    }
}
