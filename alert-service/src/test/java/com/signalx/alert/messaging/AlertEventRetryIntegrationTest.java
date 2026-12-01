package com.signalx.alert.messaging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.signalx.alert.messaging.AlertCreatedEvent;
import com.signalx.alert.service.NotificationService;

@SpringBootTest(properties = {
	"spring.rabbitmq.listener.simple.auto-startup=false",
	"spring.rabbitmq.listener.simple.retry.initial-interval=10ms",
	"spring.rabbitmq.listener.simple.retry.max-interval=50ms"
})
@Import(AlertEventRetryIntegrationTest.RetryTestConfiguration.class)
class AlertEventRetryIntegrationTest {

	private static final String TEST_EXCHANGE = "signalx.alerts.retry-test.exchange";
	private static final String TEST_QUEUE = "signalx.alerts.retry-test.queue";
	private static final String TEST_ROUTING_KEY = "signalx.alerts.retry-test.created";
	private static final String TEST_DLQ = "signalx.alerts.retry-test.dlq";
	private static final String TEST_DLQ_ROUTING_KEY = "signalx.alerts.retry-test.dead";
	private static final String TEST_LISTENER_ID = "signalx-alert-retry-test-listener";

	@Autowired
	private RabbitTemplate rabbitTemplate;

	@Autowired
	private RabbitAdmin rabbitAdmin;

	@Autowired
	private RabbitListenerEndpointRegistry listenerRegistry;

	@MockitoBean
	private NotificationService notificationService;

	@Test
	void retriesFailedNotificationThenRoutesMessageToDeadLetterQueue() {
		AtomicInteger attempts = new AtomicInteger();
		doAnswer(invocation -> {
			attempts.incrementAndGet();
			throw new IllegalStateException("test-only simulated notification failure");
		}).when(notificationService).process(any(AlertCreatedEvent.class));

		AlertCreatedEvent event = new AlertCreatedEvent(
			UUID.randomUUID(),
			"retry-test-incident",
			"FIRE",
			"CRITICAL",
			"Test-only failure scenario",
			"OPEN",
			Instant.parse("2026-12-01T12:00:00Z"));

		var listenerContainer = listenerRegistry.getListenerContainer(TEST_LISTENER_ID);
		assertNotNull(listenerContainer);
		listenerContainer.start();

		try {
			rabbitTemplate.convertAndSend(TEST_EXCHANGE, TEST_ROUTING_KEY, event);
			Message deadLetteredMessage = rabbitTemplate.receive(TEST_DLQ, 20_000);

			assertNotNull(deadLetteredMessage, "Expected the exhausted message in the DLQ");
			assertEquals(event, rabbitTemplate.getMessageConverter().fromMessage(deadLetteredMessage));
			verify(notificationService, times(4)).process(event);
			assertEquals(4, attempts.get());
		}
		finally {
			listenerContainer.stop();
			rabbitAdmin.deleteQueue(TEST_QUEUE);
			rabbitAdmin.deleteQueue(TEST_DLQ);
			rabbitAdmin.deleteExchange(TEST_EXCHANGE);
		}
	}

	@TestConfiguration(proxyBeanMethods = false)
	static class RetryTestConfiguration {

		@Bean
		DirectExchange retryTestExchange() {
			return new DirectExchange(TEST_EXCHANGE, true, false);
		}

		@Bean
		Queue retryTestQueue() {
			return QueueBuilder.durable(TEST_QUEUE)
				.deadLetterExchange(TEST_EXCHANGE)
				.deadLetterRoutingKey(TEST_DLQ_ROUTING_KEY)
				.build();
		}

		@Bean
		Queue retryTestDeadLetterQueue() {
			return QueueBuilder.durable(TEST_DLQ).build();
		}

		@Bean
		Binding retryTestQueueBinding(Queue retryTestQueue, DirectExchange retryTestExchange) {
			return BindingBuilder.bind(retryTestQueue)
				.to(retryTestExchange)
				.with(TEST_ROUTING_KEY);
		}

		@Bean
		Binding retryTestDeadLetterQueueBinding(
				Queue retryTestDeadLetterQueue,
				DirectExchange retryTestExchange) {
			return BindingBuilder.bind(retryTestDeadLetterQueue)
				.to(retryTestExchange)
				.with(TEST_DLQ_ROUTING_KEY);
		}

		@Bean
		RetryTestListener retryTestListener(NotificationService notificationService) {
			return new RetryTestListener(notificationService);
		}
	}

	static class RetryTestListener {

		private final NotificationService notificationService;

		RetryTestListener(NotificationService notificationService) {
			this.notificationService = notificationService;
		}

		@RabbitListener(id = TEST_LISTENER_ID, queues = TEST_QUEUE)
		public void onMessage(AlertCreatedEvent event) {
			this.notificationService.process(event);
		}
	}
}
