package com.signalx.alert.messaging;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

import com.signalx.alert.config.RabbitMQConfig;

@Service
public class AlertEventPublisher {

	private final RabbitTemplate rabbitTemplate;

	public AlertEventPublisher(RabbitTemplate rabbitTemplate) {
		this.rabbitTemplate = rabbitTemplate;
	}

	public void publishAlertCreated(AlertCreatedEvent event) {
		rabbitTemplate.convertAndSend(
			RabbitMQConfig.ALERTS_EXCHANGE,
			RabbitMQConfig.ALERTS_ROUTING_KEY,
			event);
	}
}
