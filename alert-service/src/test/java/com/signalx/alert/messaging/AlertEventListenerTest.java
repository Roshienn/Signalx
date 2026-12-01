package com.signalx.alert.messaging;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.signalx.alert.service.NotificationService;

class AlertEventListenerTest {

	@Test
	void delegatesProcessingAndPropagatesFailuresForRetryHandling() {
		NotificationService notificationService = mock(NotificationService.class);
		AlertEventListener listener = new AlertEventListener(notificationService);
		AlertCreatedEvent event = new AlertCreatedEvent(
			UUID.randomUUID(), "INC002", "FIRE", "CRITICAL",
			"Major fire", "OPEN", Instant.parse("2026-12-01T12:00:00Z"));
		IllegalStateException failure = new IllegalStateException("notification failure");
		doThrow(failure).when(notificationService).process(event);

		assertThrows(IllegalStateException.class, () -> listener.onAlertCreated(event));
		verify(notificationService).process(event);
	}
}
