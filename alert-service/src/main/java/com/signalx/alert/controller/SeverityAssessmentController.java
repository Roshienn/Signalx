package com.signalx.alert.controller;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.signalx.alert.model.AlertSeverity;
import com.signalx.alert.model.AssessSeverityRequest;
import com.signalx.alert.model.AssessSeverityResponse;
import com.signalx.alert.service.SeverityAssessmentService;

@RestController
@RequestMapping("/api/alerts")
public class SeverityAssessmentController {

	private final SeverityAssessmentService severityAssessmentService;

	public SeverityAssessmentController(SeverityAssessmentService severityAssessmentService) {
		this.severityAssessmentService = severityAssessmentService;
	}

	@PostMapping("/assess-severity")
	public ResponseEntity<AssessSeverityResponse> assessSeverity(
			@Valid @RequestBody AssessSeverityRequest request) {
		AlertSeverity severity = severityAssessmentService.assess(request.type(), request.description());
		return ResponseEntity.ok(new AssessSeverityResponse(request.incidentId(), severity));
	}
}
