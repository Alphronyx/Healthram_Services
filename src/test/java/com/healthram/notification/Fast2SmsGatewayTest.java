/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.entry;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.healthram.domain.notification.config.Fast2SmsProperties;
import com.healthram.domain.notification.config.Fast2SmsProperties.Route;
import com.healthram.domain.notification.service.impl.sms.Fast2SmsGateway;
import com.healthram.domain.notification.service.impl.sms.SmsGatewayException;
import com.healthram.domain.notification.service.impl.sms.SmsMessage;
import com.healthram.domain.notification.service.impl.sms.SmsResult;
import com.healthram.domain.notification.service.impl.sms.SmsTemplate;

/** The Fast2SMS gateway, against a local stand-in for Fast2SMS's API. */
class Fast2SmsGatewayTest {

  private static final String KEY = "test-api-key";
  private static final String OTP_TEXT = "482913 is your HealthRam sign-in code.";
  private static final String HINDI_TEXT = "HealthRam: अब हम पिन कोड 751001 पर डिलीवरी करते हैं।";
  private static final Map<String, String> TEMPLATES =
      Map.of("otp", "171001", "delivery-available-en", "171002", "delivery-available-or", "171003");

  private StubHttpServer fast2sms;

  @BeforeEach
  void start() throws IOException {
    fast2sms = new StubHttpServer();
    fast2sms.answer(200, "{\"return\":true,\"request_id\":\"req-42\",\"message\":[\"SMS sent\"]}");
  }

  @AfterEach
  void stop() {
    fast2sms.close();
  }

  private Fast2SmsProperties properties(Route route, String senderId) {
    return new Fast2SmsProperties(
        KEY, route, senderId, TEMPLATES, fast2sms.uri(), Duration.ofSeconds(2));
  }

  private Fast2SmsGateway gateway(Route route) {
    return new Fast2SmsGateway(properties(route, "HLTRAM"), new ObjectMapper());
  }

  private static SmsMessage otp(String to) {
    return new SmsMessage(to, SmsTemplate.OTP, "en", List.of("482913", "5"), OTP_TEXT);
  }

  private static SmsMessage deliveryAvailable(String language, String text) {
    return new SmsMessage(
        "+919437000001", SmsTemplate.DELIVERY_AVAILABLE, language, List.of("751001"), text);
  }

  @Test
  @DisplayName("Quick route: GET bulkV2 with the text, 10-digit number and key in the header")
  void quickRoute() {
    var result = gateway(Route.QUICK).send(otp("+919437000001"));

    assertThat(result).isEqualTo(new SmsResult.Accepted("req-42"));
    assertThat(fast2sms.method()).isEqualTo("GET");
    assertThat(fast2sms.path()).isEqualTo("/dev/bulkV2");
    assertThat(fast2sms.headers()).containsEntry("authorization", KEY);
    assertThat(fast2sms.query())
        .containsOnly(
            entry("route", "q"), entry("message", OTP_TEXT), entry("numbers", "9437000001"));
  }

  @Test
  @DisplayName("Quick route: a Hindi text is sent as Unicode, intact")
  void quickRouteUnicode() {
    gateway(Route.QUICK).send(deliveryAvailable("hi", HINDI_TEXT));

    assertThat(fast2sms.query())
        .containsEntry("message", HINDI_TEXT)
        .containsEntry("language", "unicode");
  }

  @Test
  @DisplayName("DLT route: sends the sender id, template message id and variables, not the text")
  void dltRoute() {
    gateway(Route.DLT).send(otp("+919437000001"));

    assertThat(fast2sms.query())
        .containsEntry("route", "dlt")
        .containsEntry("sender_id", "HLTRAM")
        .containsEntry("message", "171001")
        .containsEntry("variables_values", "482913|5")
        .containsEntry("numbers", "9437000001");
  }

  @Test
  @DisplayName("DLT route: the language's own template, else the English one")
  void dltTemplatePerLanguage() {
    var gateway = gateway(Route.DLT);

    gateway.send(deliveryAvailable("or", "odia text"));
    assertThat(fast2sms.query()).containsEntry("message", "171003");

    gateway.send(deliveryAvailable("hi", HINDI_TEXT));
    assertThat(fast2sms.query()).containsEntry("message", "171002");
  }

  @Test
  @DisplayName("a refused recipient (invalid number) is Rejected, not a gateway failure")
  void recipientRefused() {
    fast2sms.answer(400, "{\"return\":false,\"status_code\":411,\"message\":\"Invalid Numbers\"}");

    assertThat(gateway(Route.QUICK).send(otp("+919437000001")))
        .isEqualTo(new SmsResult.Rejected("411", "Invalid Numbers"));
  }

  @Test
  @DisplayName("a gateway error (wrong key, no balance) throws, without the key in the message")
  void gatewayError() {
    fast2sms.answer(401, "{\"return\":false,\"status_code\":412,\"message\":\"Invalid API key\"}");
    var gateway = gateway(Route.QUICK);

    assertThatThrownBy(() -> gateway.send(otp("+919437000001")))
        .isInstanceOf(SmsGatewayException.class)
        .hasMessageContaining("412")
        .hasMessageNotContaining(KEY);

    fast2sms.answer(400, "{\"return\":false,\"status_code\":416,\"message\":\"low balance\"}");
    assertThatThrownBy(() -> gateway.send(otp("+919437000001")))
        .isInstanceOf(SmsGatewayException.class)
        .hasMessageContaining("416");
  }

  @Test
  @DisplayName("an answer that is not JSON, or HTTP 200 without return=true, throws")
  void unreadableAnswer() {
    var gateway = gateway(Route.QUICK);

    fast2sms.answer(502, "<html>Bad Gateway</html>");
    assertThatThrownBy(() -> gateway.send(otp("+919437000001")))
        .isInstanceOf(SmsGatewayException.class)
        .hasMessageContaining("HTTP 502");

    fast2sms.answer(200, "{\"return\":false}");
    assertThatThrownBy(() -> gateway.send(otp("+919437000001")))
        .isInstanceOf(SmsGatewayException.class);
  }

  @Test
  @DisplayName("a number outside India is Rejected without calling Fast2SMS")
  void notIndian() {
    var result = gateway(Route.QUICK).send(otp("+447700900123"));

    assertThat(result).isInstanceOf(SmsResult.Rejected.class);
    assertThat(fast2sms.requests()).isZero();
  }

  @Test
  @DisplayName("an unreachable Fast2SMS throws")
  void unreachable() {
    var gateway = gateway(Route.QUICK);
    fast2sms.close();

    assertThatThrownBy(() -> gateway.send(otp("+919437000001")))
        .isInstanceOf(SmsGatewayException.class);
  }

  @Test
  @DisplayName("incomplete settings stop the start, and toString hides the key")
  void settings() {
    var noKey =
        new Fast2SmsProperties(" ", Route.QUICK, null, null, fast2sms.uri(), Duration.ofSeconds(2));
    assertThatThrownBy(noKey::requireComplete).hasMessageContaining("FAST2SMS_API_KEY");

    assertThatThrownBy(properties(Route.DLT, null)::requireComplete)
        .hasMessageContaining("FAST2SMS_SENDER_ID");

    var noOtpTemplate =
        new Fast2SmsProperties(
            KEY,
            Route.DLT,
            "HLTRAM",
            Map.of("otp", " ", "delivery-available-en", "171002"),
            fast2sms.uri(),
            Duration.ofSeconds(2));
    assertThatThrownBy(noOtpTemplate::requireComplete).hasMessageContaining("'otp'");

    assertThat(properties(Route.QUICK, null).toString()).doesNotContain(KEY);
  }
}
