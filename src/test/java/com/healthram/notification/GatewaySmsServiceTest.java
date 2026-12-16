/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.HealthRamException;
import com.healthram.domain.notification.config.OtpAutofillProperties;
import com.healthram.domain.notification.service.impl.GatewaySmsService;
import com.healthram.domain.notification.service.impl.sms.SmsGateway;
import com.healthram.domain.notification.service.impl.sms.SmsGatewayException;
import com.healthram.domain.notification.service.impl.sms.SmsMessage;
import com.healthram.domain.notification.service.impl.sms.SmsResult;
import com.healthram.domain.notification.service.impl.sms.SmsTemplate;

import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

/** The vendor-independent SMS service: rendering, circuit breaker, metrics and error mapping. */
class GatewaySmsServiceTest {

  private static final String MOBILE = "+919437000001";

  private final SimpleMeterRegistry meters = new SimpleMeterRegistry();

  /** A gateway that records each message and answers with the given function. */
  private static final class FakeGateway implements SmsGateway {
    final List<SmsMessage> sent = new ArrayList<>();
    Function<SmsMessage, SmsResult> answer = m -> new SmsResult.Accepted("id-1");

    @Override
    public String name() {
      return "fake";
    }

    @Override
    public SmsResult send(SmsMessage message) {
      sent.add(message);
      return answer.apply(message);
    }
  }

  private GatewaySmsService service(SmsGateway... gateways) {
    return service(new OtpAutofillProperties(null, null), gateways);
  }

  private GatewaySmsService service(OtpAutofillProperties autofill, SmsGateway... gateways) {
    var beans = new StaticListableBeanFactory();
    for (var i = 0; i < gateways.length; i++) {
      beans.addBean("gateway" + i, gateways[i]);
    }
    var breakers =
        CircuitBreakerRegistry.of(
            CircuitBreakerConfig.custom()
                .slidingWindowSize(2)
                .minimumNumberOfCalls(2)
                .failureRateThreshold(50)
                .build());
    return new GatewaySmsService(
        beans.getBeanProvider(SmsGateway.class), breakers, meters, autofill);
  }

  private double count(String outcome) {
    var counter =
        meters
            .find("healthram.sms")
            .tags("provider", "fake", "template", "otp", "outcome", outcome)
            .counter();
    return counter == null ? 0 : counter.count();
  }

  private static void assertUnavailable(Runnable call) {
    assertThatThrownBy(call::run)
        .isInstanceOfSatisfying(
            HealthRamException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.SERVICE_UNAVAILABLE));
  }

  @Test
  @DisplayName("an OTP goes to the gateway as text and as template variables, and is counted")
  void otp() {
    var gateway = new FakeGateway();

    service(gateway).sendOtp(MOBILE, "en", "482913", 5);

    var message = gateway.sent.getFirst();
    assertThat(message.to()).isEqualTo(MOBILE);
    assertThat(message.template()).isEqualTo(SmsTemplate.OTP);
    assertThat(message.variables()).containsExactly("482913", "5");
    assertThat(message.text())
        .startsWith("482913 is your HealthRam sign-in code")
        .contains("5 min");
    assertThat(message.toString()).doesNotContain("482913").doesNotContain("9437000001");
    assertThat(count("accepted")).isEqualTo(1);
  }

  @Test
  @DisplayName("with auto-fill set up, the SMS ends with the Android app hash and @domain #code")
  void otpAutofill() {
    var gateway = new FakeGateway();

    service(new OtpAutofillProperties("FA+9qCX9VSu", "app.healthram.in"), gateway)
        .sendOtp(MOBILE, "or", "482913", 5);

    var message = gateway.sent.getFirst();
    assertThat(message.text()).endsWith("\n\nFA+9qCX9VSu\n@app.healthram.in #482913");
    assertThat(message.text().lines().toList().getLast()).isEqualTo("@app.healthram.in #482913");
    assertThat(message.variables()).containsExactly("482913", "5", "482913");
  }

  @Test
  @DisplayName(
      "the OTP is in the language chosen on screen 1.1, else English; the code comes first")
  void otpLanguage() {
    var gateway = new FakeGateway();
    var service = service(gateway);

    service.sendOtp(MOBILE, "hi", "482913", 5);
    service.sendOtp(MOBILE, "or", "482913", 5);
    service.sendOtp(MOBILE, "ta", "482913", 5);
    service.sendOtp(MOBILE, null, "482913", 5);

    assertThat(gateway.sent)
        .extracting(SmsMessage::languageCode)
        .containsExactly("hi", "or", "en", "en");
    assertThat(gateway.sent.get(0).text()).startsWith("482913 ").contains("HealthRam", "5 मिनट");
    assertThat(gateway.sent.get(1).text()).startsWith("482913 ").contains("HealthRam", "5 ମିନିଟ୍");
    assertThat(gateway.sent)
        .allSatisfy(m -> assertThat(m.variables()).containsExactly("482913", "5"));
  }

  @Test
  @DisplayName("the delivery notice is in the patient's language, else English")
  void deliveryLanguage() {
    var gateway = new FakeGateway();
    var service = service(gateway);

    service.sendDeliveryAvailable(MOBILE, "or", "751001");
    service.sendDeliveryAvailable(MOBILE, "ta", "751001");

    assertThat(gateway.sent).extracting(SmsMessage::languageCode).containsExactly("or", "en");
    assertThat(gateway.sent.getLast().variables()).containsExactly("751001");
    assertThat(gateway.sent.getLast().text()).contains("751001");
  }

  @Test
  @DisplayName("a refused recipient is SERVICE_UNAVAILABLE but does not open the circuit")
  void rejected() {
    var gateway = new FakeGateway();
    gateway.answer = m -> new SmsResult.Rejected("411", "Invalid Numbers");
    var service = service(gateway);

    for (var i = 0; i < 4; i++) {
      assertUnavailable(() -> service.sendOtp(MOBILE, "en", "482913", 5));
    }

    assertThat(gateway.sent).hasSize(4);
    assertThat(count("rejected")).isEqualTo(4);
    assertThat(count("circuit_open")).isZero();
  }

  @Test
  @DisplayName("repeated gateway failures open the circuit: later calls fail without the vendor")
  void circuitOpens() {
    var gateway = new FakeGateway();
    gateway.answer =
        m -> {
          throw new SmsGatewayException("Fast2SMS error 416 (HTTP 400): low balance");
        };
    var service = service(gateway);

    for (var i = 0; i < 3; i++) {
      assertUnavailable(() -> service.sendOtp(MOBILE, "en", "482913", 5));
    }

    assertThat(gateway.sent).hasSize(2);
    assertThat(count("failed")).isEqualTo(2);
    assertThat(count("circuit_open")).isEqualTo(1);
  }

  @Test
  @DisplayName("without a gateway the application does not start")
  void noGateway() {
    assertThatThrownBy(this::service)
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("SMS_PROVIDER");
  }
}
