package com.signalx.incidentservice.service;

import com.signalx.incidentservice.client.AlertServiceClient;
import com.signalx.incidentservice.model.Incident;
import com.signalx.incidentservice.repository.IncidentRepository;
import java.util.List;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

@Service
public class IncidentService {

    private static final Logger logger = LoggerFactory.getLogger(IncidentService.class);

    private final IncidentRepository incidentRepository;
    private final AlertServiceClient alertServiceClient;

    public IncidentService(
            IncidentRepository incidentRepository, AlertServiceClient alertServiceClient) {
        this.incidentRepository = incidentRepository;
        this.alertServiceClient = alertServiceClient;
    }

    public Incident createIncident(Incident incident) {
        applyDefaultStatus(incident);
        incident.setSeverity("PENDING");
        Incident savedIncident = incidentRepository.save(incident);

        try {
            AlertServiceClient.SeverityAssessmentResponse assessment =
                    alertServiceClient.assessSeverity(savedIncident);
            if (assessment == null
                    || !Objects.equals(savedIncident.getId(), assessment.incidentId())
                    || assessment.severity() == null
                    || assessment.severity().isBlank()) {
                throw new IllegalStateException("Alert Service returned an invalid assessment");
            }

            savedIncident.setSeverity(assessment.severity());
            return incidentRepository.save(savedIncident);
        } catch (ResourceAccessException exception) {
            logger.warn(
                    "Alert Service is unavailable for incident {}; severity remains PENDING",
                    savedIncident.getId(),
                    exception);
            return savedIncident;
        } catch (RestClientResponseException exception) {
            if (!exception.getStatusCode().is5xxServerError()) {
                throw exception;
            }
            logger.warn(
                    "Alert Service returned HTTP {} for incident {}; severity remains PENDING",
                    exception.getStatusCode(),
                    savedIncident.getId(),
                    exception);
            return savedIncident;
        }
    }

    public List<Incident> getAllIncidents() {
        return incidentRepository.findAll();
    }

    public Incident getIncidentById(Long id) {
        return incidentRepository.findById(id)
                .orElseThrow(() -> incidentNotFound(id));
    }

    public Incident updateIncident(Long id, Incident updatedIncident) {
        Incident existingIncident = getIncidentById(id);
        existingIncident.setType(updatedIncident.getType());
        existingIncident.setLocation(updatedIncident.getLocation());
        existingIncident.setDescription(updatedIncident.getDescription());
        existingIncident.setSeverity(updatedIncident.getSeverity());
        existingIncident.setStatus(updatedIncident.getStatus());
        applyDefaultStatus(existingIncident);
        return incidentRepository.save(existingIncident);
    }

    public void deleteIncident(Long id) {
        incidentRepository.delete(getIncidentById(id));
    }

    private void applyDefaultStatus(Incident incident) {
        if (incident.getStatus() == null || incident.getStatus().isBlank()) {
            incident.setStatus("REPORTED");
        }
    }

    private ResponseStatusException incidentNotFound(Long id) {
        return new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Incident with ID " + id + " was not found");
    }
}
