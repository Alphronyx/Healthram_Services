/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.notification.service.impl;

import java.io.IOException;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.HealthRamException;
import com.healthram.common.util.PhoneNumbers;
import com.healthram.domain.notification.config.TwilioProperties;
import com.healthram.domain.notification.service.SmsService;

import lombok.extern.slf4j.Slf4j;

/**
 * {@link SmsService} that sends through Twilio's Messages API. Active when {@code
 * healthram.sms.twilio.enabled=true}, in any profile, and then replaces the logging service.
 *
 * <p>Neither the OTP nor the full mobile number is ever logged. A failure becomes {@code
 * SERVICE_UNAVAILABLE}; the OTP service then discards the unsent code, so the user can ask again.
 */
@Slf4j
@Service
@ConditionalOnProperty(prefix = "healthram.sms.twilio", name = "enabled", havingValue = "true")
public class TwilioSmsService implements SmsService {

  /** Twilio error code for a recipient not verified on a trial account. */
  static final int TRIAL_UNVERIFIED_NUMBER = 21608;

  private final RestClient restClient;
  private final ObjectMapper objectMapper;
  private final String messagesPath;
  private final String fromNumber;

  /**
   * Creates the service.
   *
   * @param properties the Twilio settings
   * @param objectMapper reads Twilio's error responses
   */
  public TwilioSmsService(TwilioProperties properties, ObjectMapper objectMapper) {
    var requestFactory =
        new JdkClientHttpRequestFactory(
            HttpClient.newBuilder().connectTimeout(properties.timeout()).build());
    requestFactory.setReadTimeout(properties.timeout());
    this.restClient =
        RestClient.builder()
            .baseUrl(properties.apiBaseUrl().toString())
            .requestFactory(requestFactory)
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
  public void sendOtp(String mobileE164, String otp, long validityMinutes) {
    var form = new LinkedMultiValueMap<String, String>();
    form.add("To", mobileE164);
    form.add("From", fromNumber);
    form.add("Body", message(otp, validityMinutes));
    try {
      restClient
          .post()
          .uri(messagesPath)
          .contentType(MediaType.APPLICATION_FORM_URLENCODED)
          .body(form)
          .retrieve()
          .onStatus(HttpStatusCode::isError, (request, response) -> fail(response, mobileE164))
          .toBodilessEntity();
    } catch (ResourceAccessException e) {
      log.error("Twilio unreachable for {}: {}", PhoneNumbers.mask(mobileE164), e.getMessage());
      throw new HealthRamException(ErrorCode.SERVICE_UNAVAILABLE, "Twilio unreachable");
    }
    log.info("OTP SMS accepted by Twilio for {}", PhoneNumbers.mask(mobileE164));
  }

  /**
   * Returns the message text.
   *
   * @param otp the code
   * @param validityMinutes its validity
   * @return the text
   */
  static String message(String otp, long validityMinutes) {
    return "HealthRam: "
        + otp
        + " is your sign-in code. It is valid for "
        + validityMinutes
        + " minutes. Do not share it with anyone.";
  }

  private void fail(ClientHttpResponse response, String mobileE164) throws IOException {
    var code = errorCode(response);
    var masked = PhoneNumbers.mask(mobileE164);
    if (code == TRIAL_UNVERIFIED_NUMBER) {
      log.error(
          "Twilio refused {}: a trial account sends only to numbers verified in the Twilio"
              + " console (Phone Numbers > Verified Caller IDs)",
          masked);
    } else {
      log.error(
          "Twilio refused {}: HTTP {}, Twilio error {}", masked, response.getStatusCode(), code);
    }
    throw new HealthRamException(ErrorCode.SERVICE_UNAVAILABLE, "Twilio error " + code);
  }

  private int errorCode(ClientHttpResponse response) {
    try {
      JsonNode body = objectMapper.readTree(response.getBody());
      return body.path("code").asInt(0);
    } catch (IOException | RuntimeException e) {
      return 0;
    }
  }
}
