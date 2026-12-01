package com.signalx.alert.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.signalx.alert.messaging.AlertCreatedEvent;

@Service
public class NotificationService {

	private static final Logger logger = LoggerFactory.getLogger(NotificationService.class);

	public void process(AlertCreatedEvent event) {
		logger.info(
			"Simulated alert notification: alertId={}, incidentId={}, incidentType={}, severity={}, message={}, status={}, createdAt={}",
			event.alertId(),
			event.incidentId(),
			event.incidentType(),
			event.severity(),
			event.message(),
			event.status(),
			event.createdAt());
	}
}
