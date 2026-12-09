/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.infrastructure.kafka.producer;

import java.util.concurrent.CompletableFuture;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;

import com.healthram.infrastructure.kafka.event.HealthRamEvent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Generic Kafka event producer for all HealthRam domain events.
 *
 * <p>Use {@link HealthRamEvent#of(String, String, Object)} to build the event, then call {@link
 * #publish(String, HealthRamEvent)}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class HealthRamEventProducer {

  private final KafkaTemplate<String, HealthRamEvent> kafkaTemplate;

  /**
   * Publishes an event asynchronously.
   *
   * @param topic Kafka topic (use constants from {@link com.healthram.common.constant.KafkaTopics})
   * @param event the event to publish
   * @return a {@link CompletableFuture} of the send result
   */
  public CompletableFuture<SendResult<String, HealthRamEvent>> publish(
      String topic, HealthRamEvent event) {
    return kafkaTemplate
        .send(topic, event.correlationId(), event)
        .whenComplete(
            (result, ex) -> {
              if (ex != null) {
                log.error(
                    "Failed to publish event: topic={}, eventType={}, correlationId={}",
                    topic,
                    event.eventType(),
                    event.correlationId(),
                    ex);
              } else {
                log.debug(
                    "Event published: topic={}, eventType={}, offset={}",
                    topic,
                    event.eventType(),
                    result.getRecordMetadata().offset());
              }
            });
  }
}
