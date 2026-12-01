package com.signalx.alert.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record AssessSeverityRequest(
		@NotNull Long incidentId,
		@NotBlank String type,
		@NotBlank String location,
		@NotBlank String description) {
}
