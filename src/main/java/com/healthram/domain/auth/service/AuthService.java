/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service;

import com.healthram.common.util.PhoneUtil;
import com.healthram.config.AppProperties;
import com.healthram.domain.auth.dto.request.SendOtpRequest;
import com.healthram.domain.auth.dto.request.VerifyOtpRequest;
import com.healthram.domain.auth.dto.response.AuthTokenResponse;
import com.healthram.domain.patient.entity.Patient;
import com.healthram.domain.patient.repository.PatientRepository;
import java.time.Duration;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Orchestrates the OTP-based authentication flow.
 *
 * <ol>
 *   <li>Normalise mobile number.
 *   <li>Generate and store OTP via {@link OtpService}.
 *   <li>Dispatch OTP via {@link com.healthram.domain.notification.service.SmsService} (TODO).
 *   <li>On verify: validate OTP, upsert patient record, issue JWT.
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

  private final OtpService otpService;
  private final JwtTokenService jwtTokenService;
  private final PatientRepository patientRepository;
  private final AppProperties appProperties;

  /**
   * Sends an OTP to the given mobile number.
   *
   * @param request validated {@link SendOtpRequest}
   */
  public void sendOtp(SendOtpRequest request) {
    var mobile = PhoneUtil.normalise(request.mobileNumber());
    var otp = otpService.generateAndStore(mobile);

    // TODO: inject SmsService and dispatch OTP
    // smsService.sendOtp(mobile, otp);

    log.info("OTP dispatched for mobile={}", PhoneUtil.mask(mobile));
    // In local dev, log OTP for testing (remove in prod!)
    log.debug("DEV OTP for {} = {}", PhoneUtil.mask(mobile), otp);
  }

  /**
   * Verifies the OTP and returns a JWT on success. If the patient does not exist, a skeleton record
   * is created (they complete their profile in subsequent requests).
   *
   * @param request validated {@link VerifyOtpRequest}
   * @return {@link AuthTokenResponse} containing the JWT and patient metadata
   */
  @Transactional
  public AuthTokenResponse verifyOtp(VerifyOtpRequest request) {
    var mobile = PhoneUtil.normalise(request.mobileNumber());
    otpService.validate(mobile, request.otp());

    // Upsert patient record
    var existingPatient = patientRepository.findByMobileNumber(mobile);
    var isNewPatient = existingPatient.isEmpty();

    var patient =
        existingPatient.orElseGet(
            () -> {
              var newPatient = Patient.builder().mobileNumber(mobile).build();
              return patientRepository.save(newPatient);
            });

    var ttlDays = appProperties.security().sessionTtlDays();
    var ttlSeconds = Duration.ofDays(ttlDays).toSeconds();

    var token = jwtTokenService.generateToken(patient.getId(), PhoneUtil.mask(mobile));

    log.info(
        "Patient authenticated: patientId={}, isNew={}", patient.getId(), isNewPatient);

    return new AuthTokenResponse(token, patient.getId().toString(), isNewPatient, ttlSeconds);
  }
}
