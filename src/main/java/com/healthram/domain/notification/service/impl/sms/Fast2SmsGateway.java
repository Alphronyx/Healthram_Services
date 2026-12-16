/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.notification.service.impl.sms;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriBuilder;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.healthram.domain.notification.config.Fast2SmsProperties;
import com.healthram.domain.notification.config.Fast2SmsProperties.Route;

import lombok.extern.slf4j.Slf4j;

/**
 * {@link SmsGateway} for Fast2SMS ({@code https://www.fast2sms.com/dev/bulkV2}), an Indian gateway.
 * Active when {@code healthram.sms.provider=fast2sms}.
 *
 * <ul>
 *   <li><b>Quick route</b> ({@code route=q}): sends the full text; no DLT registration, priced per
 *       SMS. For tests and the time before DLT approval.
 *   <li><b>DLT route</b> ({@code route=dlt}): sends the registered template's message id and its
 *       variables from the registered sender id. Required for production traffic in India.
 * </ul>
 *
 * <p>The key goes in the {@code authorization} header, never in the URL. Fast2SMS answers errors
 * with HTTP 400, 401 or 403 and a numeric {@code status_code}; a recipient error (invalid or
 * blocked number) is {@link SmsResult.Rejected}, every other error is a {@link
 * SmsGatewayException}.
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "healthram.sms", name = "provider", havingValue = "fast2sms")
public class Fast2SmsGateway implements SmsGateway {

  static final String PATH = "/dev/bulkV2";

  /** Fast2SMS sends only to Indian mobile numbers, as 10 digits. */
  private static final Pattern INDIAN_MOBILE = Pattern.compile("\\+91([6-9][0-9]{9})");

  /**
   * Errors about the recipient, not the gateway: numbers missing (405), invalid (411), on the DND
   * list (427), too many messages to the same number (995).
   */
  private static final Set<Integer> RECIPIENT_ERRORS = Set.of(405, 411, 427, 995);

  private final RestClient restClient;
  private final ObjectMapper objectMapper;
  private final Fast2SmsProperties properties;

  /**
   * Creates the gateway; stops the application if the settings are incomplete.
   *
   * @param properties the Fast2SMS settings
   * @param objectMapper reads Fast2SMS's answers
   */
  public Fast2SmsGateway(Fast2SmsProperties properties, ObjectMapper objectMapper) {
    properties.requireComplete();
    this.properties = properties;
    this.objectMapper = objectMapper;
    this.restClient =
        GatewayHttp.restClient(properties.apiBaseUrl(), properties.timeout())
            .defaultHeader("authorization", properties.apiKey())
            .build();
    log.info("SMS through Fast2SMS, {} route", properties.route());
  }

  /** {@inheritDoc} */
  @Override
  public String name() {
    return "fast2sms";
  }

  /** {@inheritDoc} */
  @Override
  public SmsResult send(SmsMessage message) {
    var mobile = INDIAN_MOBILE.matcher(message.to());
    if (!mobile.matches()) {
      return new SmsResult.Rejected("not-indian", "Fast2SMS sends only to Indian mobile numbers");
    }
    var params = parameters(message, mobile.group(1));
    try {
      return restClient
          .get()
          .uri(uri -> withQuery(uri, params))
          .exchange((request, response) -> outcome(response.getStatusCode(), body(response)));
    } catch (ResourceAccessException e) {
      throw new SmsGatewayException("Fast2SMS unreachable: " + e.getMessage(), e);
    }
  }

  /**
   * The query parameters for the route; insertion order is kept for readable logs at the vendor.
   */
  private Map<String, String> parameters(SmsMessage message, String tenDigits) {
    var params = new LinkedHashMap<String, String>();
    if (properties.route() == Route.DLT) {
      params.put("route", "dlt");
      params.put("sender_id", properties.senderId());
      params.put(
          "message",
          properties
              .dltTemplateId(message.template().key(), message.languageCode())
              .orElseThrow(
                  () ->
                      new SmsGatewayException(
                          "no DLT template id for "
                              + message.template().key()
                              + " in "
                              + message.languageCode())));
      params.put("variables_values", String.join("|", message.variables()));
    } else {
      params.put("route", "q");
      params.put("message", message.text());
      // Hindi and Odia need the Unicode setting (Fast2SMS error 417 otherwise). The parameter is
      // not in the current docs; confirm with the first Hindi message on the Quick route.
      if (!StandardCharsets.US_ASCII.newEncoder().canEncode(message.text())) {
        params.put("language", "unicode");
      }
    }
    params.put("numbers", tenDigits);
    return params;
  }

  /**
   * Each value is a URI variable, so the builder encodes it fully ({@code |}, {@code +}, Hindi).
   */
  private static java.net.URI withQuery(UriBuilder uri, Map<String, String> params) {
    uri.path(PATH);
    params.keySet().forEach(name -> uri.queryParam(name, "{" + name + "}"));
    return uri.build(params);
  }

  private JsonNode body(org.springframework.http.client.ClientHttpResponse response) {
    try {
      return objectMapper.readTree(response.getBody());
    } catch (IOException | RuntimeException e) {
      return objectMapper.createObjectNode();
    }
  }

  /** Reads Fast2SMS's answer: {@code "return": true} on success, a {@code status_code} if not. */
  SmsResult outcome(HttpStatusCode status, JsonNode body) {
    if (status.is2xxSuccessful() && body.path("return").asBoolean(false)) {
      return new SmsResult.Accepted(body.path("request_id").asText(""));
    }
    var code = body.path("status_code").asInt(status.value());
    var reason = reason(body.path("message"));
    if (RECIPIENT_ERRORS.contains(code)) {
      return new SmsResult.Rejected(String.valueOf(code), reason);
    }
    throw new SmsGatewayException(
        "Fast2SMS error " + code + " (HTTP " + status.value() + "): " + reason);
  }

  /** The message is a string or an array of strings, depending on the answer. */
  private static String reason(JsonNode message) {
    if (message.isArray()) {
      var parts = new java.util.ArrayList<String>();
      message.forEach(m -> parts.add(m.asText()));
      return String.join("; ", parts);
    }
    return message.asText("no message");
  }
}
