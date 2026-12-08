/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.config.kafka;

import com.healthram.infrastructure.kafka.event.HealthRamEvent;
import java.util.Map;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.listener.ContainerProperties.AckMode;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.serializer.JsonSerializer;
import org.springframework.util.backoff.FixedBackOff;

/**
 * Kafka configuration for HealthRam.
 *
 * <p>Producer configuration:
 *
 * <ul>
 *   <li>Key: {@link StringSerializer}
 *   <li>Value: {@link JsonSerializer} → {@link HealthRamEvent}
 *   <li>Acks=all for durability; retries=3 with backoff.
 * </ul>
 *
 * <p>Consumer configuration:
 *
 * <ul>
 *   <li>Manual acknowledgment mode – consumers call {@code ack.acknowledge()} explicitly.
 *   <li>Default error handler with {@link FixedBackOff} (3 attempts, 1 s interval); unrecoverable
 *       messages are logged and skipped.
 * </ul>
 */
@Configuration
public class KafkaConfig {

  @Bean
  public ProducerFactory<String, HealthRamEvent> producerFactory(KafkaProperties kafkaProperties) {
    Map<String, Object> configs = kafkaProperties.buildProducerProperties(null);
    configs.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
    configs.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, JsonSerializer.class);
    // Add type info to payload header so the consumer can deserialise generically
    configs.put(JsonSerializer.ADD_TYPE_INFO_HEADERS, true);
    return new DefaultKafkaProducerFactory<>(configs);
  }

  @Bean
  public KafkaTemplate<String, HealthRamEvent> kafkaTemplate(
      ProducerFactory<String, HealthRamEvent> producerFactory) {
    return new KafkaTemplate<>(producerFactory);
  }

  @Bean
  public ConcurrentKafkaListenerContainerFactory<String, HealthRamEvent>
      kafkaListenerContainerFactory(
          ConsumerFactory<String, HealthRamEvent> consumerFactory) {
    var factory = new ConcurrentKafkaListenerContainerFactory<String, HealthRamEvent>();
    factory.setConsumerFactory(consumerFactory);
    factory.getContainerProperties().setAckMode(AckMode.MANUAL_IMMEDIATE);

    // Retry up to 3 times with 1-second fixed back-off before logging and skipping
    var errorHandler = new DefaultErrorHandler(new FixedBackOff(1000L, 3));
    factory.setCommonErrorHandler(errorHandler);

    return factory;
  }
}
