/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.HealthRamException;
import com.healthram.domain.notification.config.TwilioProperties;
import com.healthram.domain.notification.service.impl.TwilioSmsService;
import com.sun.net.httpserver.HttpServer;

/** The Twilio SMS client, against a local stand-in for Twilio's API. */
class TwilioSmsServiceTest {

  private static final String SID = "AC" + "0123456789abcdef".repeat(2);
  private static final String TOKEN = "test-auth-token";
  private static final String FROM = "+15005550006";

  private HttpServer server;
  private final AtomicReference<String> path = new AtomicReference<>();
  private final AtomicReference<String> authorization = new AtomicReference<>();
  private final AtomicReference<String> form = new AtomicReference<>();
  private volatile int status = 201;
  private volatile String response = "{\"sid\":\"SM123\",\"status\":\"queued\"}";

  @BeforeEach
  void startServer() throws IOException {
    server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext(
        "/",
        exchange -> {
          path.set(exchange.getRequestURI().getPath());
          authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
          form.set(
              URLDecoder.decode(
                  new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8),
                  StandardCharsets.UTF_8));
          var bytes = response.getBytes(StandardCharsets.UTF_8);
          exchange.getResponseHeaders().add("Content-Type", "application/json");
          exchange.sendResponseHeaders(status, bytes.length);
          exchange.getResponseBody().write(bytes);
          exchange.close();
        });
    server.start();
  }

  @AfterEach
  void stopServer() {
    server.stop(0);
  }

  private TwilioSmsService service() {
    var properties =
        new TwilioProperties(
            true,
            SID,
            TOKEN,
            FROM,
            URI.create("http://127.0.0.1:" + server.getAddress().getPort()),
            Duration.ofSeconds(2));
    assertThat(properties.isComplete()).isTrue();
    return new TwilioSmsService(properties, new ObjectMapper());
  }

  @Test
  @DisplayName("posts the message to the account's Messages resource with basic auth")
  void sends() {
    service().sendOtp("+919437000001", "482913", 5);

    assertThat(path.get()).isEqualTo("/2010-04-01/Accounts/" + SID + "/Messages.json");
    assertThat(authorization.get())
        .isEqualTo(
            "Basic "
                + Base64.getEncoder()
                    .encodeToString((SID + ":" + TOKEN).getBytes(StandardCharsets.UTF_8)));
    assertThat(form.get())
        .contains("To=+919437000001")
        .contains("From=" + FROM)
        .contains("482913 is your sign-in code")
        .contains("valid for 5 minutes");
  }

  @Test
  @DisplayName("a refusal by Twilio becomes SERVICE_UNAVAILABLE")
  void refused() {
    status = 400;
    response = "{\"code\":21608,\"message\":\"unverified\",\"status\":400}";

    assertThatThrownBy(() -> service().sendOtp("+919437000001", "482913", 5))
        .isInstanceOfSatisfying(
            HealthRamException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.SERVICE_UNAVAILABLE));
  }

  @Test
  @DisplayName("an unreachable Twilio becomes SERVICE_UNAVAILABLE")
  void unreachable() {
    var sms = service();
    server.stop(0);

    assertThatThrownBy(() -> sms.sendOtp("+919437000001", "482913", 5))
        .isInstanceOf(HealthRamException.class);
  }

  @Test
  @DisplayName("an enabled but incomplete configuration is rejected")
  void incomplete() {
    var properties =
        new TwilioProperties(
            true, "not-a-sid", "", "9437000001", URI.create("https://api.twilio.com"), null);
    assertThat(properties.isComplete()).isFalse();
    assertThat(properties.toString()).doesNotContain(TOKEN);
  }
}
