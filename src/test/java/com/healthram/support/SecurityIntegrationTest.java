/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.support;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.sql.DataSource;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.data.redis.LettuceClientConfigurationBuilderCustomizer;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.fppt.jedismock.RedisServer;
import com.healthram.domain.auth.service.Totp;
import com.healthram.domain.notification.service.SmsService;
import com.zaxxer.hikari.HikariDataSource;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import io.lettuce.core.ClientOptions;
import io.lettuce.core.protocol.ProtocolVersion;

/**
 * Base class for the integration tests: the full application over HTTP (MockMvc), with an embedded
 * PostgreSQL loaded with the project's schema scripts and sample data ({@link TestDatabase}) and an
 * in-process Redis server, so it runs without Docker.
 *
 * <p>Every test starts from a clean state: a fresh copy of the sample database, empty Redis, real
 * time, no recorded SMS.
 */
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureObservability(tracing = false)
@ActiveProfiles("test")
@Import(SecurityIntegrationTest.TestBeans.class)
public abstract class SecurityIntegrationTest {

  /** One Redis server for the whole test run; contexts are cached and share it. */
  private static final RedisServer REDIS = startRedis();

  /** Default client IP of MockMvc requests. */
  protected static final String DEFAULT_IP = "127.0.0.1";

  @Autowired protected MockMvc mockMvc;
  @Autowired protected ObjectMapper objectMapper;
  @Autowired protected StringRedisTemplate redis;
  @Autowired protected JdbcClient jdbc;
  @Autowired private DataSource dataSource;
  @Autowired protected MutableClock clock;
  @Autowired protected RecordingSmsService sms;
  @Autowired protected RecordingStaffInvitationSender invitations;

  private final ListAppender<ILoggingEvent> auditLog = new ListAppender<>();

  @DynamicPropertySource
  static void redisProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.data.redis.host", REDIS::getHost);
    registry.add("spring.data.redis.port", REDIS::getBindPort);
    registry.add("spring.datasource.url", TestDatabase::url);
    registry.add("spring.datasource.username", () -> "postgres");
    registry.add("spring.datasource.password", () -> "postgres");
  }

  @BeforeEach
  void resetState() throws java.sql.SQLException {
    redis.execute(
        (RedisCallback<Void>)
            connection -> {
              connection.serverCommands().flushAll();
              return null;
            });
    dataSource.unwrap(HikariDataSource.class).getHikariPoolMXBean().softEvictConnections();
    TestDatabase.reset();
    clock.reset();
    sms.reset();
    invitations.reset();
    auditLog.list.clear();
    auditLog.start();
    ((Logger) LoggerFactory.getLogger("SECURITY_AUDIT")).addAppender(auditLog);
  }

  @AfterEach
  void detachAuditLog() {
    ((Logger) LoggerFactory.getLogger("SECURITY_AUDIT")).detachAppender(auditLog);
  }

  // ── Inspection ────────────────────────────────────────────────────────

  /**
   * Returns the security audit log lines written during the current test.
   *
   * @return the formatted messages
   */
  protected List<String> auditLines() {
    return auditLog.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
  }

  /**
   * Decodes the payload of a JWT without verifying it.
   *
   * @param jwt the compact JWT
   * @return the claims
   */
  protected JsonNode jwtClaims(String jwt) {
    return decodeJwtPart(jwt, 1);
  }

  /**
   * Decodes the header of a JWT without verifying it.
   *
   * @param jwt the compact JWT
   * @return the header
   */
  protected JsonNode jwtHeader(String jwt) {
    return decodeJwtPart(jwt, 0);
  }

  /**
   * Moves the clock past the OTP resend cool-down, so that a test can sign the same number in
   * again.
   */
  protected void clearOtpCooldowns() {
    clock.advance(Duration.ofSeconds(31));
  }

  /**
   * Returns every Redis key and string/hash value, to check what is stored.
   *
   * @return one line per key with its value(s)
   */
  protected String redisDump() {
    var dump = new StringBuilder();
    var keys = redis.keys("*");
    if (keys == null) {
      return "";
    }
    for (var key : keys) {
      dump.append(key).append(" = ");
      var type = redis.type(key);
      if (type != null && "hash".equalsIgnoreCase(type.code())) {
        dump.append(redis.opsForHash().entries(key));
      } else if (type != null && "string".equalsIgnoreCase(type.code())) {
        dump.append(redis.opsForValue().get(key));
      } else if (type != null && "set".equalsIgnoreCase(type.code())) {
        dump.append(redis.opsForSet().members(key));
      }
      dump.append('\n');
    }
    return dump.toString();
  }

  private JsonNode decodeJwtPart(String jwt, int index) {
    try {
      var json = Base64.getUrlDecoder().decode(jwt.split("\\.")[index]);
      return objectMapper.readTree(new String(json, StandardCharsets.UTF_8));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  // ── Requests ──────────────────────────────────────────────────────────

  /**
   * Sends a JSON POST without a token from the default IP.
   *
   * @param path the path below the context path
   * @param body the JSON body
   * @return the result
   */
  protected ResultActions post(String path, Object body) {
    return perform(json(MockMvcRequestBuilders.post(path), body));
  }

  /**
   * Sends a JSON POST with a bearer token.
   *
   * @param path the path below the context path
   * @param accessToken the access token
   * @param body the JSON body, or {@code null}
   * @return the result
   */
  protected ResultActions post(String path, String accessToken, Object body) {
    var request =
        MockMvcRequestBuilders.post(path)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken);
    return perform(body == null ? request : json(request, body));
  }

  /**
   * Sends a GET with a bearer token.
   *
   * @param path the path below the context path
   * @param accessToken the access token
   * @return the result
   */
  protected ResultActions getAs(String path, String accessToken) {
    return perform(
        MockMvcRequestBuilders.get(path)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken));
  }

  /**
   * Sends a DELETE with a bearer token.
   *
   * @param path the path below the context path
   * @param accessToken the access token
   * @return the result
   */
  protected ResultActions deleteAs(String path, String accessToken) {
    return perform(
        MockMvcRequestBuilders.delete(path)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken));
  }

  /**
   * Sends a JSON PUT with a bearer token.
   *
   * @param path the path below the context path
   * @param accessToken the access token
   * @param body the JSON body
   * @return the result
   */
  protected ResultActions putAs(String path, String accessToken, Object body) {
    return perform(
        json(
            MockMvcRequestBuilders.put(path)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken),
            body));
  }

  /**
   * Sends a JSON PATCH with a bearer token.
   *
   * @param path the path below the context path
   * @param accessToken the access token
   * @param body the JSON body
   * @return the result
   */
  protected ResultActions patchAs(String path, String accessToken, Object body) {
    return perform(
        json(
            MockMvcRequestBuilders.patch(path)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken),
            body));
  }

  /**
   * Returns the access token of a sample staff member.
   *
   * @param email the e-mail address
   * @return the access token
   */
  protected String staffToken(String email) {
    return signInStaff(email).get("accessToken").asText();
  }

  /**
   * Completes an invitation as the invited person would: sets the password from the e-mailed link,
   * then sets up the authenticator app.
   *
   * @param email the invited address
   * @param password the new password
   * @return the token response of the first sign-in
   */
  protected JsonNode completeInvitation(String email, String password) {
    var challenge =
        body(
            expectOk(
                post(
                    "/v1/auth/staff/invitation/accept",
                    Map.of("token", invitations.lastToken(email), "password", password))));
    if (!"TOTP_ENROLMENT".equals(challenge.get("step").asText())) {
      throw new AssertionError("Expected TOTP_ENROLMENT but got " + challenge);
    }
    var secret = challenge.get("enrolment").get("secret").asText();
    return body(
        expectOk(staffCodeStep(challenge.get("challengeId").asText(), nextTotpCode(secret))));
  }

  /**
   * Sends a JSON POST without a token from a given client IP.
   *
   * @param path the path below the context path
   * @param body the JSON body
   * @param clientIp the client IP address
   * @return the result
   */
  protected ResultActions postFrom(String path, Object body, String clientIp) {
    return perform(
        json(MockMvcRequestBuilders.post(path), body)
            .with(
                request -> {
                  request.setRemoteAddr(clientIp);
                  return request;
                }));
  }

  /**
   * Performs a request, wrapping checked exceptions.
   *
   * @param request the request
   * @return the result
   */
  protected ResultActions perform(MockHttpServletRequestBuilder request) {
    try {
      return mockMvc.perform(request);
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  /**
   * Parses a response body as JSON.
   *
   * @param result the result
   * @return the JSON
   */
  protected JsonNode body(ResultActions result) {
    try {
      return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, Object body) {
    try {
      return request
          .contentType(MediaType.APPLICATION_JSON)
          .content(body instanceof String s ? s : objectMapper.writeValueAsString(body));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  // ── Flows ─────────────────────────────────────────────────────────────

  /**
   * Requests a sign-in OTP and returns it.
   *
   * @param mobile a 10-digit mobile number
   * @return the OTP that was "sent"
   */
  protected String requestOtp(String mobile) {
    expectOk(post("/v1/auth/otp", Map.of("mobileNumber", mobile)));
    return sms.lastOtp("+91" + mobile);
  }

  /**
   * Returns a device description, as the apps send it.
   *
   * @param installationId the app installation id
   * @return the JSON object
   */
  protected static Map<String, Object> device(String installationId) {
    return Map.of("platform", "ANDROID", "installationId", installationId, "label", "Test phone");
  }

  /**
   * Signs a consumer in with OTP, creating the account if needed.
   *
   * @param mobile a 10-digit mobile number
   * @return the token response
   */
  protected JsonNode signInConsumer(String mobile) {
    var otp = requestOtp(mobile);
    var request = new HashMap<String, Object>();
    request.put("mobileNumber", mobile);
    request.put("otp", otp);
    request.put("device", device("install-" + mobile));
    return body(expectOk(post("/v1/auth/otp/verify", request)));
  }

  /**
   * Returns the current authenticator code for a Base32 secret. Moves the clock to the next
   * 30-second step first, so that every call gives a code that has not been used yet.
   *
   * @param base32Secret the secret
   * @return the 6-digit code
   */
  protected String nextTotpCode(String base32Secret) {
    clock.advance(Duration.ofSeconds(Totp.STEP_SECONDS));
    return Totp.generate(Totp.fromBase32(base32Secret), Totp.stepAt(clock.instant()));
  }

  /**
   * Starts a staff sign-in with the sample password.
   *
   * @param email the e-mail address
   * @return the challenge response
   */
  protected JsonNode staffPasswordStep(String email) {
    return body(
        expectOk(
            post(
                "/v1/auth/staff/login",
                Map.of("email", email, "password", TestDatabase.STAFF_PASSWORD))));
  }

  /**
   * Sends the authenticator code of a staff sign-in.
   *
   * @param challengeId the challenge from the password step
   * @param code the authenticator code
   * @return the result
   */
  protected ResultActions staffCodeStep(String challengeId, String code) {
    return post(
        "/v1/auth/staff/login/verify",
        Map.of("challengeId", challengeId, "code", code, "device", device("staff-browser")));
  }

  /**
   * Signs an active sample staff member in with password and authenticator code.
   *
   * @param email the e-mail address
   * @return the token response
   */
  protected JsonNode signInStaff(String email) {
    var challenge = staffPasswordStep(email);
    return body(
        expectOk(
            staffCodeStep(
                challenge.get("challengeId").asText(),
                nextTotpCode(TestDatabase.STAFF_TOTP_SECRET))));
  }

  /**
   * Returns a wrong code of the same length.
   *
   * @param code the correct code
   * @return a different 6-digit code
   */
  protected static String wrongCode(String code) {
    return code.equals("000000") ? "111111" : "000000";
  }

  /**
   * Checks for HTTP 200, showing the response body if it is something else.
   *
   * @param result the result
   * @return the result
   */
  protected static ResultActions expectOk(ResultActions result) {
    var response = result.andReturn().getResponse();
    if (response.getStatus() != 200) {
      try {
        throw new AssertionError(
            "Expected 200 but got " + response.getStatus() + ": " + response.getContentAsString());
      } catch (java.io.UnsupportedEncodingException e) {
        throw new AssertionError(e);
      }
    }
    return result;
  }

  private static RedisServer startRedis() {
    try {
      return RedisServer.newRedisServer().start();
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot start in-process Redis", e);
    }
  }

  /** Test replacements: controllable clock, recording SMS gateway, RESP2 Redis client. */
  @TestConfiguration
  public static class TestBeans {

    /**
     * Returns the controllable clock; being primary, it replaces the application {@link Clock}.
     *
     * @return the clock
     */
    @Bean
    @Primary
    public MutableClock testClock() {
      return new MutableClock();
    }

    /**
     * Returns the recording SMS gateway; being primary, it replaces every other {@link SmsService}.
     *
     * @return the SMS service
     */
    @Bean
    @Primary
    public RecordingSmsService recordingSmsService() {
      return new RecordingSmsService();
    }

    /**
     * Returns the recording invitation sender; being primary, it replaces the logging one.
     *
     * @return the sender
     */
    @Bean
    @Primary
    public RecordingStaffInvitationSender recordingStaffInvitationSender() {
      return new RecordingStaffInvitationSender();
    }

    /**
     * Uses RESP2, which the in-process Redis server speaks.
     *
     * @return the customizer
     */
    @Bean
    public LettuceClientConfigurationBuilderCustomizer resp2() {
      return builder ->
          builder.clientOptions(
              ClientOptions.builder().protocolVersion(ProtocolVersion.RESP2).build());
    }
  }
}
