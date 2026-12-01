package com.signalx.alert.model;

import java.time.Instant;
import java.util.UUID;

public record Alert(
		UUID id,
		String incidentId,
		String severity,
		String message,
		String status,
		Instant createdAt) {
}
