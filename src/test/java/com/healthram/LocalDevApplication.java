/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.Socket;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.data.redis.LettuceClientConfigurationBuilderCustomizer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import com.github.fppt.jedismock.RedisServer;

import io.lettuce.core.ClientOptions;
import io.lettuce.core.protocol.ProtocolVersion;

/**
 * Runs the application on a developer machine without Docker: one click, no setup.
 *
 * <ul>
 *   <li>Profile {@code local} is activated automatically.
 *   <li><b>PostgreSQL:</b> the local server configured in {@code application-local.yml}, with the
 *       schema already created by the SQL scripts; the application never creates tables. For the
 *       sample staff to sign in, run {@code dev/dev_staff_credentials.sql} once.
 *   <li><b>Redis:</b> uses a server on {@code localhost:6379} if one runs; otherwise starts an
 *       in-process Redis (jedis-mock) whose data is lost on restart, so sessions end then.
 *   <li><b>Kafka:</b> not needed until a producer or listener is added.
 * </ul>
 *
 * <p>Run from the IDE ("HealthRam (local)" run configuration, or this class's {@code main}) or with
 * {@code mvn spring-boot:test-run}. It lives in {@code src/test} so that the in-process Redis never
 * reaches the production jar.
 */
public final class LocalDevApplication {

  private static final Logger LOG = LoggerFactory.getLogger(LocalDevApplication.class);

  private static final String REDIS_HOST = "localhost";
  private static final int REDIS_PORT = 6379;

  private LocalDevApplication() {}

  /**
   * Starts the local services, then the application.
   *
   * @param args command-line arguments
   */
  public static void main(String[] args) {
    var app = SpringApplication.from(HealthRamApplication::main).withAdditionalProfiles("local");
    if (isListening(REDIS_HOST, REDIS_PORT)) {
      LOG.info("Redis: using the server already running on {}:{}", REDIS_HOST, REDIS_PORT);
    } else {
      startEmbeddedRedis();
      app = app.with(EmbeddedRedisClient.class);
    }
    app.run(args);
  }

  // ── Redis ───────────────────────────────────────────────────────────────

  private static void startEmbeddedRedis() {
    try {
      var server = RedisServer.newRedisServer(REDIS_PORT).start();
      Runtime.getRuntime().addShutdownHook(new Thread(() -> stopQuietly(server)));
      LOG.info("Redis: started in-process on {}:{} (not persisted)", REDIS_HOST, REDIS_PORT);
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot start in-process Redis on port " + REDIS_PORT, e);
    }
  }

  private static boolean isListening(String host, int port) {
    try (var socket = new Socket()) {
      socket.connect(new InetSocketAddress(host, port), 300);
      return true;
    } catch (IOException e) {
      return false;
    }
  }

  private static void stopQuietly(RedisServer server) {
    try {
      server.stop();
    } catch (IOException e) {
      // shutting down anyway
    }
  }

  /** The in-process Redis speaks RESP2 only. */
  @TestConfiguration(proxyBeanMethods = false)
  static class EmbeddedRedisClient {

    /**
     * Makes Lettuce use RESP2.
     *
     * @return the customizer
     */
    @Bean
    LettuceClientConfigurationBuilderCustomizer resp2() {
      return builder ->
          builder.clientOptions(
              ClientOptions.builder().protocolVersion(ProtocolVersion.RESP2).build());
    }
  }
}
