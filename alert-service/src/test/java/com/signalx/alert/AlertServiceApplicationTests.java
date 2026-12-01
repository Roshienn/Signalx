package com.signalx.alert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.hamcrest.Matchers.hasSize;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.rabbitmq.autoconfigure.RabbitProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.signalx.alert.messaging.AlertCreatedEvent;
import com.signalx.alert.messaging.AlertEventPublisher;

@AutoConfigureMockMvc
@SpringBootTest(properties = "spring.rabbitmq.listener.simple.auto-startup=false")
class AlertServiceApplicationTests {

	@Autowired
	private RabbitProperties rabbitProperties;

	@Autowired
	private MessageConverter messageConverter;

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private AlertEventPublisher alertEventPublisher;

	@Test
	void contextLoads() {
	}

	@Test
	void configuresBoundedRabbitListenerRetriesWithoutRequeue() {
		RabbitProperties.SimpleContainer listener = rabbitProperties.getListener().getSimple();

		assertEquals(3L, listener.getRetry().getMaxRetries());
		assertFalse(listener.getDefaultRequeueRejected());
	}

	@Test
	void convertsAlertEventsToAndFromJson() {
		AlertCreatedEvent event = new AlertCreatedEvent(
			UUID.randomUUID(),
			"INC002",
			"FIRE",
			"CRITICAL",
			"Major fire",
			"OPEN",
			Instant.parse("2026-12-01T12:00:00Z"));

		Message message = messageConverter.toMessage(event, new MessageProperties());

		assertEquals(event, messageConverter.fromMessage(message));
	}

	@Test
	void invalidAlertRequestDoesNotPublishAnEvent() throws Exception {
		mockMvc.perform(post("/api/alerts")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"incidentId":"INC002","incidentType":"FIRE","message":""}
					"""))
			.andExpect(status().isBadRequest());

		verifyNoInteractions(alertEventPublisher);
	}

	@Test
	void severityAssessmentEndpointReturnsOnlyItsDtoWithoutCreatingAnAlert() throws Exception {
		mockMvc.perform(post("/api/alerts/assess-severity")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"incidentId":42,"type":"Flood","location":"Riverside","description":"Heavy rainfall is causing the river to rise"}
					"""))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.incidentId").value(42))
			.andExpect(jsonPath("$.severity").value("HIGH"))
			.andExpect(jsonPath("$.*", hasSize(2)));

		verifyNoInteractions(alertEventPublisher);
		mockMvc.perform(get("/api/alerts"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$", hasSize(0)));
	}

}
