package com.signalx.incidentservice.service;

import com.signalx.incidentservice.client.AlertServiceClient;
import com.signalx.incidentservice.model.Incident;
import com.signalx.incidentservice.repository.IncidentRepository;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.ResourceAccessException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class IncidentServiceTest {

    @Test
    void savesIncidentBeforeApplyingSuccessfulSeverityAssessment() {
        IncidentRepository repository = mock(IncidentRepository.class);
        AlertServiceClient alertServiceClient = mock(AlertServiceClient.class);
        List<String> savedSeverities = new ArrayList<>();
        when(repository.save(any(Incident.class))).thenAnswer(invocation -> {
            Incident incident = invocation.getArgument(0);
            savedSeverities.add(incident.getSeverity());
            if (incident.getId() == null) {
                incident.setId(42L);
            }
            return incident;
        });
        when(alertServiceClient.assessSeverity(any(Incident.class))).thenAnswer(invocation -> {
            Incident savedIncident = invocation.getArgument(0);
            return new AlertServiceClient.SeverityAssessmentResponse(
                    savedIncident.getId(), "HIGH");
        });

        Incident createdIncident = service(repository, alertServiceClient)
                .createIncident(newIncident());

        assertEquals(42L, createdIncident.getId());
        assertEquals("HIGH", createdIncident.getSeverity());
        assertEquals(List.of("PENDING", "HIGH"), savedSeverities);
        var callOrder = inOrder(repository, alertServiceClient);
        callOrder.verify(repository).save(any(Incident.class));
        callOrder.verify(alertServiceClient).assessSeverity(createdIncident);
        callOrder.verify(repository).save(any(Incident.class));
    }

    @Test
    void keepsSavedIncidentPendingWhenAlertServiceIsUnavailable() {
        IncidentRepository repository = mock(IncidentRepository.class);
        AlertServiceClient alertServiceClient = mock(AlertServiceClient.class);
        List<String> savedSeverities = new ArrayList<>();
        when(repository.save(any(Incident.class))).thenAnswer(invocation -> {
            Incident incident = invocation.getArgument(0);
            savedSeverities.add(incident.getSeverity());
            if (incident.getId() == null) {
                incident.setId(42L);
            }
            return incident;
        });
        when(alertServiceClient.assessSeverity(any(Incident.class)))
                .thenThrow(new ResourceAccessException("Connection refused"));

        Incident createdIncident = service(repository, alertServiceClient)
                .createIncident(newIncident());

        assertEquals(42L, createdIncident.getId());
        assertEquals("PENDING", createdIncident.getSeverity());
        assertEquals(List.of("PENDING"), savedSeverities);
        var callOrder = inOrder(repository, alertServiceClient);
        callOrder.verify(repository).save(any(Incident.class));
        callOrder.verify(alertServiceClient).assessSeverity(createdIncident);
    }

    private IncidentService service(
            IncidentRepository repository, AlertServiceClient alertServiceClient) {
        return new IncidentService(repository, alertServiceClient);
    }

    private Incident newIncident() {
        Incident incident = new Incident();
        incident.setType("Flood");
        incident.setLocation("Riverside");
        incident.setDescription("Heavy rainfall");
        return incident;
    }
}
