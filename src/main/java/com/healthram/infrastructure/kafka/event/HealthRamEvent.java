/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.infrastructure.kafka.event;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Standard Kafka event envelope for all HealthRam domain events.
 *
 * <p>Topic naming: {@code healthram.{domain}.{event}} – see {@link
 * com.healthram.common.constant.KafkaTopics}.
 *
 * @param eventId unique event UUID (auto-generated)
 * @param eventType UPPER_SNAKE_CASE event type (e.g. {@code PRESCRIPTION_VERIFIED})
 * @param eventVersion semantic version (e.g. {@code "1.0"})
 * @param source originating service ({@code "healthram-service"})
 * @param occurredAt UTC instant of occurrence
 * @param correlationId patient or order ID for correlation
 * @param payload domain-specific event payload
 * @param metadata optional key-value metadata
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record HealthRamEvent(
    String eventId,
    String eventType,
    String eventVersion,
    String source,
    Instant occurredAt,
    String correlationId,
    Object payload,
    Map<String, Object> metadata) {

  /** Creates a fully-populated event with auto-generated ID and current timestamp. */
  public static HealthRamEvent of(String eventType, String correlationId, Object payload) {
    return new HealthRamEvent(
        UUID.randomUUID().toString(),
        eventType,
        "1.0",
        "healthram-service",
        Instant.now(),
        correlationId,
        payload,
        null);
  }
}
