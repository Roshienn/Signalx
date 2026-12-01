package com.signalx.alert.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.DefaultJacksonJavaTypeMapper;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Qualifier;

import tools.jackson.databind.json.JsonMapper;

import com.signalx.alert.messaging.AlertCreatedEvent;

@Configuration
public class RabbitMQConfig {

	public static final String ALERTS_EXCHANGE = "signalx.alerts.exchange";
	public static final String ALERTS_QUEUE = "signalx.alerts.queue";
	public static final String ALERTS_ROUTING_KEY = "signalx.alerts.created";
	public static final String ALERTS_DLQ = "signalx.alerts.dlq";
	public static final String ALERTS_DLQ_ROUTING_KEY = "signalx.alerts.dlq";

	@Bean
	DirectExchange alertsExchange() {
		return new DirectExchange(ALERTS_EXCHANGE, true, false);
	}

	@Bean
	Queue alertsQueue() {
		return QueueBuilder.durable(ALERTS_QUEUE)
			.deadLetterExchange(ALERTS_EXCHANGE)
			.deadLetterRoutingKey(ALERTS_DLQ_ROUTING_KEY)
			.build();
	}

	@Bean
	Queue alertsDeadLetterQueue() {
		return QueueBuilder.durable(ALERTS_DLQ).build();
	}

	@Bean
	Binding alertsQueueBinding(
			@Qualifier("alertsQueue") Queue alertsQueue,
			DirectExchange alertsExchange) {
		return BindingBuilder.bind(alertsQueue)
			.to(alertsExchange)
			.with(ALERTS_ROUTING_KEY);
	}

	@Bean
	Binding alertsDeadLetterQueueBinding(
			@Qualifier("alertsDeadLetterQueue") Queue alertsDeadLetterQueue,
			DirectExchange alertsExchange) {
		return BindingBuilder.bind(alertsDeadLetterQueue)
			.to(alertsExchange)
			.with(ALERTS_DLQ_ROUTING_KEY);
	}

	@Bean
	MessageConverter rabbitMessageConverter(JsonMapper jsonMapper) {
		JacksonJsonMessageConverter converter = new JacksonJsonMessageConverter(jsonMapper);
		DefaultJacksonJavaTypeMapper typeMapper = new DefaultJacksonJavaTypeMapper();
		typeMapper.setTrustedPackages(AlertCreatedEvent.class.getPackageName());
		converter.setJavaTypeMapper(typeMapper);
		return converter;
	}
}
