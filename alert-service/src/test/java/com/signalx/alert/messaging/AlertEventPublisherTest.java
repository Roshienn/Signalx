package com.signalx.alert.messaging;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import com.signalx.alert.config.RabbitMQConfig;

class AlertEventPublisherTest {

	@Test
	void publishesAlertCreatedEventToTheMainQueueRoute() {
		RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
		AlertEventPublisher publisher = new AlertEventPublisher(rabbitTemplate);
		AlertCreatedEvent event = new AlertCreatedEvent(
			UUID.randomUUID(),
			"INC002",
			"FIRE",
			"CRITICAL",
			"Major fire spreading across multiple floors",
			"OPEN",
			Instant.parse("2026-12-01T12:00:00Z"));

		publisher.publishAlertCreated(event);

		verify(rabbitTemplate).convertAndSend(
			RabbitMQConfig.ALERTS_EXCHANGE,
			RabbitMQConfig.ALERTS_ROUTING_KEY,
			event);
	}
}
