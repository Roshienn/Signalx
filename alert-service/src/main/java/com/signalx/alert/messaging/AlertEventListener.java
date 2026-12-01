package com.signalx.alert.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import com.signalx.alert.config.RabbitMQConfig;
import com.signalx.alert.service.NotificationService;

@Component
public class AlertEventListener {

	private static final Logger logger = LoggerFactory.getLogger(AlertEventListener.class);

	private final NotificationService notificationService;

	public AlertEventListener(NotificationService notificationService) {
		this.notificationService = notificationService;
	}

	@RabbitListener(queues = RabbitMQConfig.ALERTS_QUEUE)
	public void onAlertCreated(AlertCreatedEvent event) {
		try {
			notificationService.process(event);
		}
		catch (RuntimeException exception) {
			logger.error("Failed to process notification for alert {}; message will be retried",
				event.alertId(), exception);
			throw exception;
		}
	}
}
