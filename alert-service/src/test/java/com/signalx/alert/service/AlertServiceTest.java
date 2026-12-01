package com.signalx.alert.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.signalx.alert.exception.AlertNotFoundException;
import com.signalx.alert.messaging.AlertCreatedEvent;
import com.signalx.alert.messaging.AlertEventPublisher;
import com.signalx.alert.model.Alert;
import com.signalx.alert.model.CreateAlertRequest;

class AlertServiceTest {

	private AlertService alertService;
	private AlertEventPublisher alertEventPublisher;

	@BeforeEach
	void setUp() {
		alertEventPublisher = mock(AlertEventPublisher.class);
		alertService = new AlertService(new SeverityAssessmentService(), alertEventPublisher);
	}

	@Test
	void createsAndRetrievesAlert() {
		Alert created = alertService.createAlert(
			new CreateAlertRequest("incident-42", "DATA_LOSS", "LOW", "Customer records were lost"));

		assertNotNull(created.id());
		assertEquals("incident-42", created.incidentId());
		assertEquals("CRITICAL", created.severity());
		assertEquals("Customer records were lost", created.message());
		assertEquals("OPEN", created.status());
		assertNotNull(created.createdAt());
		assertEquals(created, alertService.getAlert(created.id()));
		assertEquals(1, alertService.getAlerts().size());

		verify(alertEventPublisher).publishAlertCreated(new AlertCreatedEvent(
			created.id(),
			"incident-42",
			"DATA_LOSS",
			"CRITICAL",
			"Customer records were lost",
			"OPEN",
			created.createdAt()));
	}

	@Test
	void throwsWhenAlertDoesNotExist() {
		assertThrows(AlertNotFoundException.class, () -> alertService.getAlert(UUID.randomUUID()));
		verifyNoInteractions(alertEventPublisher);
	}
}
