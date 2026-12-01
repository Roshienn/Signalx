package com.signalx.alert.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import com.signalx.alert.messaging.AlertCreatedEvent;

@ExtendWith(OutputCaptureExtension.class)
class NotificationServiceTest {

	@Test
	void logsNotificationWithAlertDetails(CapturedOutput output) {
		AlertCreatedEvent event = new AlertCreatedEvent(
			UUID.fromString("11111111-1111-1111-1111-111111111111"),
			"INC002",
			"FIRE",
			"CRITICAL",
			"Major fire",
			"OPEN",
			Instant.parse("2026-12-01T12:00:00Z"));

		new NotificationService().process(event);

		assertThat(output)
			.contains("Simulated alert notification")
			.contains("INC002")
			.contains("FIRE")
			.contains("CRITICAL")
			.contains("Major fire");
	}
}
