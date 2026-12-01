package com.signalx.alert.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import org.springframework.stereotype.Service;

import com.signalx.alert.exception.AlertNotFoundException;
import com.signalx.alert.messaging.AlertCreatedEvent;
import com.signalx.alert.messaging.AlertEventPublisher;
import com.signalx.alert.model.Alert;
import com.signalx.alert.model.AlertSeverity;
import com.signalx.alert.model.CreateAlertRequest;

@Service
public class AlertService {

	private final ConcurrentMap<UUID, Alert> alerts = new ConcurrentHashMap<>();

	private final SeverityAssessmentService severityAssessmentService;
	private final AlertEventPublisher alertEventPublisher;

	public AlertService(
			SeverityAssessmentService severityAssessmentService,
			AlertEventPublisher alertEventPublisher) {
		this.severityAssessmentService = severityAssessmentService;
		this.alertEventPublisher = alertEventPublisher;
	}

	public Alert createAlert(CreateAlertRequest request) {
		String incidentType = request.incidentType().trim();
		AlertSeverity severity = severityAssessmentService.assess(incidentType, request.message());
		Alert alert = new Alert(
			UUID.randomUUID(),
			request.incidentId().trim(),
			severity.name(),
			request.message().trim(),
			"OPEN",
			Instant.now());

		alertEventPublisher.publishAlertCreated(new AlertCreatedEvent(
			alert.id(),
			alert.incidentId(),
			incidentType,
			alert.severity(),
			alert.message(),
			alert.status(),
			alert.createdAt()));
		alerts.put(alert.id(), alert);
		return alert;
	}

	public List<Alert> getAlerts() {
		return List.copyOf(alerts.values());
	}

	public Alert getAlert(UUID id) {
		Alert alert = alerts.get(id);
		if (alert == null) {
			throw new AlertNotFoundException(id);
		}
		return alert;
	}
}
