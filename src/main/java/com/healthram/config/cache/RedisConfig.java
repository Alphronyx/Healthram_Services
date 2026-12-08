/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.config.cache;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.jsontype.BasicPolymorphicTypeValidator;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.time.Duration;
import org.springframework.boot.autoconfigure.cache.RedisCacheManagerBuilderCustomizer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

/**
 * Redis configuration for HealthRam.
 *
 * <p>Provides:
 *
 * <ul>
 *   <li>A generic {@link RedisTemplate} with {@link StringRedisSerializer} for keys and
 *       {@link GenericJackson2JsonRedisSerializer} for values.
 *   <li>Spring Cache abstraction backed by Redis (used by {@code @Cacheable} annotations).
 *   <li>Default TTL of 30 minutes; individual caches can override via
 *       {@link RedisCacheManagerBuilderCustomizer}.
 * </ul>
 *
 * <p>Connection pooling (Lettuce + Apache Commons Pool2) is configured via
 * {@code spring.data.redis.lettuce.pool.*} in application.yml.
 */
@Configuration
@EnableCaching
public class RedisConfig {

  /** Default cache TTL – overridden per cache name where needed. */
  private static final Duration DEFAULT_TTL = Duration.ofMinutes(30);

  @Bean
  public ObjectMapper redisObjectMapper() {
    var ptv =
        BasicPolymorphicTypeValidator.builder().allowIfSubType(Object.class).build();
    return new ObjectMapper()
        .registerModule(new JavaTimeModule())
        .activateDefaultTyping(ptv, ObjectMapper.DefaultTyping.NON_FINAL);
  }

  @Bean
  public RedisTemplate<String, Object> redisTemplate(
      RedisConnectionFactory connectionFactory, ObjectMapper redisObjectMapper) {
    var template = new RedisTemplate<String, Object>();
    template.setConnectionFactory(connectionFactory);

    var keySerializer = new StringRedisSerializer();
    var valueSerializer = new GenericJackson2JsonRedisSerializer(redisObjectMapper);

    template.setKeySerializer(keySerializer);
    template.setValueSerializer(valueSerializer);
    template.setHashKeySerializer(keySerializer);
    template.setHashValueSerializer(valueSerializer);
    template.afterPropertiesSet();
    return template;
  }

  @Bean
  public RedisCacheConfiguration defaultCacheConfiguration(ObjectMapper redisObjectMapper) {
    return RedisCacheConfiguration.defaultCacheConfig()
        .entryTtl(DEFAULT_TTL)
        .serializeKeysWith(
            RedisSerializationContext.SerializationPair.fromSerializer(new StringRedisSerializer()))
        .serializeValuesWith(
            RedisSerializationContext.SerializationPair.fromSerializer(
                new GenericJackson2JsonRedisSerializer(redisObjectMapper)))
        .disableCachingNullValues();
  }

  /**
   * Customises individual cache TTLs. Each cache name is defined in
   * {@link com.healthram.common.constant.CacheKeyConstants}.
   */
  @Bean
  public RedisCacheManagerBuilderCustomizer redisCacheManagerBuilderCustomizer() {
    return builder ->
        builder
            .withCacheConfiguration(
                "medicine-catalogue",
                RedisCacheConfiguration.defaultCacheConfig().entryTtl(Duration.ofHours(6)))
            .withCacheConfiguration(
                "pharmacy-by-pin",
                RedisCacheConfiguration.defaultCacheConfig().entryTtl(Duration.ofHours(1)))
            .withCacheConfiguration(
                "patient-profile",
                RedisCacheConfiguration.defaultCacheConfig().entryTtl(Duration.ofMinutes(15)));
  }
}
