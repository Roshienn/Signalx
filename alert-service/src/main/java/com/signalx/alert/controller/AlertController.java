package com.signalx.alert.controller;

import java.net.URI;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.signalx.alert.model.Alert;
import com.signalx.alert.model.CreateAlertRequest;
import com.signalx.alert.service.AlertService;

@RestController
@RequestMapping("/api/alerts")
public class AlertController {

	private final AlertService alertService;

	public AlertController(AlertService alertService) {
		this.alertService = alertService;
	}

	@PostMapping
	public ResponseEntity<Alert> createAlert(@Valid @RequestBody CreateAlertRequest request) {
		Alert alert = alertService.createAlert(request);
		URI location = URI.create("/api/alerts/" + alert.id());
		return ResponseEntity.created(location).body(alert);
	}

	@GetMapping
	public ResponseEntity<List<Alert>> getAlerts() {
		return ResponseEntity.ok(alertService.getAlerts());
	}

	@GetMapping("/{id}")
	public ResponseEntity<Alert> getAlert(@PathVariable UUID id) {
		return ResponseEntity.ok(alertService.getAlert(id));
	}
}
