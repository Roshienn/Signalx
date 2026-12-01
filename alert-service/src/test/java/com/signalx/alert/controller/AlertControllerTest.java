package com.signalx.alert.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.signalx.alert.model.Alert;
import com.signalx.alert.model.CreateAlertRequest;
import com.signalx.alert.messaging.AlertEventPublisher;
import com.signalx.alert.service.AlertService;
import com.signalx.alert.service.SeverityAssessmentService;

import static org.mockito.Mockito.mock;

class AlertControllerTest {

	private AlertController alertController;

	@BeforeEach
	void setUp() {
		alertController = new AlertController(new AlertService(
			new SeverityAssessmentService(),
			mock(AlertEventPublisher.class)));
	}

	@Test
	void createAlertReturnsCreatedResponse() {
		ResponseEntity<Alert> response = alertController.createAlert(
			new CreateAlertRequest("incident-42", "SERVICE_OUTAGE", "LOW", "Service is unavailable"));

		assertEquals(HttpStatus.CREATED, response.getStatusCode());
		assertNotNull(response.getBody());
		assertEquals("HIGH", response.getBody().severity());
		assertEquals("/api/alerts/" + response.getBody().id(), response.getHeaders().getLocation().toString());
	}

	@Test
	void fireAlertIsCriticalEvenWhenClientSuppliesLowSeverity() {
		ResponseEntity<Alert> response = alertController.createAlert(
			new CreateAlertRequest(
				"INC002",
				"FIRE",
				"LOW",
				"Major fire spreading across multiple floors"));

		assertEquals(HttpStatus.CREATED, response.getStatusCode());
		assertNotNull(response.getBody());
		assertEquals("CRITICAL", response.getBody().severity());
	}

	@Test
	void getAlertsReturnsCreatedAlerts() {
		alertController.createAlert(new CreateAlertRequest(
			"incident-42", "PERFORMANCE_ISSUE", "CRITICAL", "Intermittent slow response"));

		ResponseEntity<?> response = alertController.getAlerts();

		assertEquals(HttpStatus.OK, response.getStatusCode());
	}
}
