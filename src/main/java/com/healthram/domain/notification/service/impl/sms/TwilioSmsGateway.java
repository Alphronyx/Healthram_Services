/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.notification.service.impl.sms;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.healthram.domain.notification.config.TwilioProperties;

import lombok.extern.slf4j.Slf4j;

/**
 * {@link SmsGateway} for Twilio's Messages API, sending the full text. Active when {@code
 * healthram.sms.provider=twilio}. Indian traffic through Twilio still needs DLT registration.
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "healthram.sms", name = "provider", havingValue = "twilio")
public class TwilioSmsGateway implements SmsGateway {

  /** Twilio error code for a recipient not verified on a trial account. */
  static final int TRIAL_UNVERIFIED_NUMBER = 21608;

  /**
   * Errors about the recipient: invalid number (21211), not a mobile (21614), unsubscribed (21610),
   * not verified on a trial account (21608).
   */
  private static final Set<Integer> RECIPIENT_ERRORS =
      Set.of(21211, 21614, 21610, TRIAL_UNVERIFIED_NUMBER);

  private final RestClient restClient;
  private final ObjectMapper objectMapper;
  private final String messagesPath;
  private final String fromNumber;

  /**
   * Creates the gateway; stops the application if the settings are incomplete.
   *
   * @param properties the Twilio settings
   * @param objectMapper reads Twilio's answers
   */
  public TwilioSmsGateway(TwilioProperties properties, ObjectMapper objectMapper) {
    properties.requireComplete();
    this.restClient =
        GatewayHttp.restClient(properties.apiBaseUrl(), properties.timeout())
            .defaultHeaders(
                headers ->
                    headers.setBasicAuth(
                        properties.accountSid(), properties.authToken(), StandardCharsets.UTF_8))
            .build();
    this.objectMapper = objectMapper;
    this.messagesPath = "/2010-04-01/Accounts/" + properties.accountSid() + "/Messages.json";
    this.fromNumber = properties.fromNumber();
    log.info("SMS through Twilio, account {}", properties.accountSid());
  }

  /** {@inheritDoc} */
  @Override
  public String name() {
    return "twilio";
  }

  /** {@inheritDoc} */
  @Override
  public SmsResult send(SmsMessage message) {
    var form = new LinkedMultiValueMap<String, String>();
    form.add("To", message.to());
    form.add("From", fromNumber);
    form.add("Body", message.text());
    try {
      return restClient
          .post()
          .uri(messagesPath)
          .contentType(MediaType.APPLICATION_FORM_URLENCODED)
          .body(form)
          .exchange((request, response) -> outcome(response.getStatusCode(), body(response)));
    } catch (ResourceAccessException e) {
      throw new SmsGatewayException("Twilio unreachable: " + e.getMessage(), e);
    }
  }

  private JsonNode body(ClientHttpResponse response) {
    try {
      return objectMapper.readTree(response.getBody());
    } catch (IOException | RuntimeException e) {
      return objectMapper.createObjectNode();
    }
  }

  private static SmsResult outcome(HttpStatusCode status, JsonNode body) {
    if (status.is2xxSuccessful()) {
      return new SmsResult.Accepted(body.path("sid").asText(""));
    }
    var code = body.path("code").asInt(0);
    if (code == TRIAL_UNVERIFIED_NUMBER) {
      return new SmsResult.Rejected(
          String.valueOf(code),
          "a trial account sends only to numbers verified in the Twilio console"
              + " (Phone Numbers > Verified Caller IDs)");
    }
    if (RECIPIENT_ERRORS.contains(code)) {
      // Twilio's message text can contain the full number, so only the code is kept.
      return new SmsResult.Rejected(String.valueOf(code), "recipient refused by Twilio");
    }
    throw new SmsGatewayException("Twilio error " + code + " (HTTP " + status.value() + ")");
  }
}
