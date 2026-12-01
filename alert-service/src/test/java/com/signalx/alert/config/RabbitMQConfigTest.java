package com.signalx.alert.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;

class RabbitMQConfigTest {

	private final RabbitMQConfig configuration = new RabbitMQConfig();

	@Test
	void declaresDurableExchangeAndQueuesWithDeadLetterRouting() {
		DirectExchange exchange = configuration.alertsExchange();
		Queue queue = configuration.alertsQueue();
		Queue deadLetterQueue = configuration.alertsDeadLetterQueue();
		Binding mainBinding = configuration.alertsQueueBinding(queue, exchange);
		Binding deadLetterBinding = configuration.alertsDeadLetterQueueBinding(deadLetterQueue, exchange);

		assertEquals(RabbitMQConfig.ALERTS_EXCHANGE, exchange.getName());
		assertTrue(exchange.isDurable());
		assertEquals(RabbitMQConfig.ALERTS_QUEUE, queue.getName());
		assertTrue(queue.isDurable());
		assertEquals(RabbitMQConfig.ALERTS_EXCHANGE, queue.getArguments().get("x-dead-letter-exchange"));
		assertEquals(RabbitMQConfig.ALERTS_DLQ_ROUTING_KEY, queue.getArguments().get("x-dead-letter-routing-key"));
		assertEquals(RabbitMQConfig.ALERTS_DLQ, deadLetterQueue.getName());
		assertTrue(deadLetterQueue.isDurable());
		assertEquals(RabbitMQConfig.ALERTS_ROUTING_KEY, mainBinding.getRoutingKey());
		assertEquals(RabbitMQConfig.ALERTS_DLQ_ROUTING_KEY, deadLetterBinding.getRoutingKey());
	}
}
