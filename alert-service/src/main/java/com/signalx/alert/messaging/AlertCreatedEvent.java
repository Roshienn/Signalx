package com.signalx.alert.messaging;

import java.time.Instant;
import java.util.UUID;

public record AlertCreatedEvent(
		UUID alertId,
		String incidentId,
		String incidentType,
		String severity,
		String message,
		String status,
		Instant createdAt) {
}
