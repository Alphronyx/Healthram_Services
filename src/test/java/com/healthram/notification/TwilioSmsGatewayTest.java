/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.healthram.domain.notification.config.TwilioProperties;
import com.healthram.domain.notification.service.impl.sms.SmsGatewayException;
import com.healthram.domain.notification.service.impl.sms.SmsMessage;
import com.healthram.domain.notification.service.impl.sms.SmsResult;
import com.healthram.domain.notification.service.impl.sms.SmsTemplate;
import com.healthram.domain.notification.service.impl.sms.TwilioSmsGateway;

/** The Twilio gateway, against a local stand-in for Twilio's API. */
class TwilioSmsGatewayTest {

  private static final String SID = "AC" + "0123456789abcdef".repeat(2);
  private static final String TOKEN = "test-auth-token";
  private static final String FROM = "+15005550006";
  private static final String TEXT = "482913 is your HealthRam sign-in code.";

  private StubHttpServer twilio;

  @BeforeEach
  void start() throws IOException {
    twilio = new StubHttpServer();
    twilio.answer(201, "{\"sid\":\"SM123\",\"status\":\"queued\"}");
  }

  @AfterEach
  void stop() {
    twilio.close();
  }

  private TwilioSmsGateway gateway() {
    return new TwilioSmsGateway(
        new TwilioProperties(SID, TOKEN, FROM, twilio.uri(), Duration.ofSeconds(2)),
        new ObjectMapper());
  }

  private static SmsMessage otp() {
    return new SmsMessage("+919437000001", SmsTemplate.OTP, "en", List.of("482913", "5"), TEXT);
  }

  @Test
  @DisplayName("posts the text to the account's Messages resource with basic auth")
  void sends() {
    assertThat(gateway().send(otp())).isEqualTo(new SmsResult.Accepted("SM123"));

    assertThat(twilio.method()).isEqualTo("POST");
    assertThat(twilio.path()).isEqualTo("/2010-04-01/Accounts/" + SID + "/Messages.json");
    assertThat(twilio.headers())
        .containsEntry(
            "authorization",
            "Basic "
                + Base64.getEncoder()
                    .encodeToString((SID + ":" + TOKEN).getBytes(StandardCharsets.UTF_8)));
    assertThat(twilio.form())
        .containsEntry("To", "+919437000001")
        .containsEntry("From", FROM)
        .containsEntry("Body", TEXT);
  }

  @Test
  @DisplayName("a refused recipient is Rejected, without Twilio's text (it can hold the number)")
  void recipientRefused() {
    twilio.answer(400, "{\"code\":21211,\"message\":\"'To' +919437000001 is not valid\"}");

    var result = gateway().send(otp());

    assertThat(result).isInstanceOf(SmsResult.Rejected.class);
    assertThat(((SmsResult.Rejected) result).code()).isEqualTo("21211");
    assertThat(((SmsResult.Rejected) result).reason()).doesNotContain("9437000001");
  }

  @Test
  @DisplayName("a gateway error throws")
  void gatewayError() {
    twilio.answer(401, "{\"code\":20003,\"message\":\"Authenticate\"}");

    assertThatThrownBy(() -> gateway().send(otp()))
        .isInstanceOf(SmsGatewayException.class)
        .hasMessageContaining("20003")
        .hasMessageNotContaining(TOKEN);
  }

  @Test
  @DisplayName("incomplete settings stop the start, and toString hides the token")
  void settings() {
    var incomplete =
        new TwilioProperties("not-a-sid", "", "9437000001", URI.create("https://x"), null);
    assertThatThrownBy(incomplete::requireComplete).hasMessageContaining("TWILIO_ACCOUNT_SID");
    assertThat(new TwilioProperties(SID, TOKEN, FROM, null, null).toString()).doesNotContain(TOKEN);
  }
}
