package com.signalx.alert.model;

import jakarta.validation.constraints.NotBlank;

/**
 * @param message incident description, also retained as the alert message
 * @param severity accepted for compatibility but ignored; severity is assessed by the service
 */
public record CreateAlertRequest(
		@NotBlank String incidentId,
		@NotBlank String incidentType,
		String severity,
		@NotBlank String message) {
}
