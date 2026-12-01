package com.signalx.alert.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.signalx.alert.model.AlertSeverity;
import com.signalx.alert.model.AssessSeverityRequest;
import com.signalx.alert.model.AssessSeverityResponse;
import com.signalx.alert.service.SeverityAssessmentService;

class SeverityAssessmentControllerTest {

	@Test
	void assessesFloodForNumericIncidentId() {
		SeverityAssessmentController controller =
			new SeverityAssessmentController(new SeverityAssessmentService());

		ResponseEntity<AssessSeverityResponse> response = controller.assessSeverity(
			new AssessSeverityRequest(
				42L,
				"Flood",
				"Riverside",
				"Heavy rainfall is causing the river to rise"));

		assertEquals(HttpStatus.OK, response.getStatusCode());
		assertEquals(new AssessSeverityResponse(42L, AlertSeverity.HIGH), response.getBody());
	}
}
