/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service.impl.attestation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.HealthRamException;
import com.healthram.common.web.ClientContext;
import com.healthram.domain.auth.dto.request.AttestationRequest;
import com.healthram.domain.auth.enums.AttestationMode;
import com.healthram.domain.auth.enums.DevicePlatform;
import com.healthram.domain.auth.enums.SecurityEvent;
import com.healthram.domain.auth.repository.AppAttestKeyRepository;
import com.healthram.domain.auth.repository.AttestationChallengeRepository;
import com.healthram.domain.auth.service.RateLimitGuard;
import com.healthram.domain.auth.service.SecurityAuditLogger;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

/** How {@code ATTESTATION_MODE} treats each verdict. */
class AttestationModeTest {

  private static final String MOBILE = "+919437000001";
  private static final ClientContext CLIENT = new ClientContext("203.0.113.7", "test");
  private static final AttestationRequest PROOF =
      new AttestationRequest(DevicePlatform.WEB, "challenge", "token", null);

  private final AttestationChallengeRepository challenges =
      mock(AttestationChallengeRepository.class);
  private final PlatformVerifier web = mock(PlatformVerifier.class);
  private final SecurityAuditLogger audit = mock(SecurityAuditLogger.class);
  private final SimpleMeterRegistry meters = new SimpleMeterRegistry();

  private AttestationServiceImpl service(AttestationMode mode) {
    when(web.platform()).thenReturn(DevicePlatform.WEB);
    when(web.isConfigured()).thenReturn(true);
    when(challenges.consume("challenge")).thenReturn(true);
    return new AttestationServiceImpl(
        AttestationSettings.of(mode, null, false),
        challenges,
        mock(AppAttestKeyRepository.class),
        mock(AppAttestVerifier.class),
        List.of(web),
        mock(RateLimitGuard.class),
        audit,
        meters,
        null,
        Clock.systemUTC());
  }

  @Test
  @DisplayName("off: nothing is checked")
  void off() {
    service(AttestationMode.OFF).check(null, MOBILE, CLIENT);
    service(AttestationMode.OFF).check(PROOF, MOBILE, CLIENT);

    verify(web, never()).verify(any(), any(), any());
    verifyNoInteractions(audit);
  }

  @Test
  @DisplayName("monitor: a missing or bad proof is let through, recorded and counted")
  void monitor() {
    when(web.verify(any(), any(), any())).thenReturn(AttestationVerdict.failed("turnstile_x"));
    var service = service(AttestationMode.MONITOR);

    assertThatNoException().isThrownBy(() -> service.check(null, MOBILE, CLIENT));
    assertThatNoException().isThrownBy(() -> service.check(PROOF, MOBILE, CLIENT));

    verify(audit)
        .record(
            eq(SecurityEvent.ATTESTATION_FAILED),
            isNull(),
            eq(com.healthram.common.util.PhoneNumbers.mask(MOBILE)),
            eq(CLIENT),
            eq("monitor null missing"));
    assertThat(count("none", "missing", "monitor")).isEqualTo(1);
    assertThat(count("web", "turnstile_x", "monitor")).isEqualTo(1);
  }

  @Test
  @DisplayName("enforce: a missing or bad proof is refused with HRAUTH021")
  void enforce() {
    when(web.verify(any(), any(), any())).thenReturn(AttestationVerdict.failed("turnstile_x"));
    var service = service(AttestationMode.ENFORCE);

    assertThatThrownBy(() -> service.check(null, MOBILE, CLIENT))
        .isInstanceOf(HealthRamException.class)
        .extracting("errorCode")
        .isEqualTo(ErrorCode.APP_NOT_VERIFIED);
    assertThatThrownBy(() -> service.check(PROOF, MOBILE, CLIENT))
        .isInstanceOf(HealthRamException.class);

    assertThat(count("web", "turnstile_x", "enforce")).isEqualTo(1);
    verify(audit)
        .record(
            eq(SecurityEvent.ATTESTATION_FAILED),
            isNull(),
            anyString(),
            eq(CLIENT),
            eq("refused WEB turnstile_x"));
  }

  @Test
  @DisplayName("enforce: a used or unknown challenge is refused without asking the provider")
  void usedChallenge() {
    var service = service(AttestationMode.ENFORCE);
    when(challenges.consume("challenge")).thenReturn(false);

    assertThatThrownBy(() -> service.check(PROOF, MOBILE, CLIENT))
        .isInstanceOf(HealthRamException.class);
    verify(web, never()).verify(any(), any(), any());
    assertThat(count("web", "challenge", "enforce")).isEqualTo(1);
  }

  @Test
  @DisplayName("enforce: when the provider cannot be reached the request goes through")
  void providerDown() {
    when(web.verify(any(), any(), any()))
        .thenReturn(AttestationVerdict.unavailable("turnstile_unreachable"));
    var service = service(AttestationMode.ENFORCE);

    assertThatNoException().isThrownBy(() -> service.check(PROOF, MOBILE, CLIENT));
    assertThat(count("web", "turnstile_unreachable", "enforce")).isEqualTo(1);
  }

  @Test
  @DisplayName("enforce: a valid proof passes, bound to the challenge and number")
  void passes() {
    when(web.verify(any(), any(), any())).thenReturn(AttestationVerdict.passed());
    var service = service(AttestationMode.ENFORCE);

    service.check(PROOF, MOBILE, CLIENT);

    verify(web).verify(PROOF, new AttestationBinding("challenge", MOBILE), "203.0.113.7");
    assertThat(count("web", "passed", "enforce")).isEqualTo(1);
  }

  private double count(String platform, String result, String mode) {
    var counter =
        meters
            .find(AttestationServiceImpl.METRIC)
            .tags("platform", platform, "result", result, "mode", mode)
            .counter();
    return counter == null ? 0 : counter.count();
  }
}
