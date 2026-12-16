/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.enrollment.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.common.web.ClientContext;
import com.healthram.config.openapi.ApiErrors;
import com.healthram.config.openapi.OpenApiConfig;
import com.healthram.domain.auth.dto.response.OtpSentResponse;
import com.healthram.domain.consent.dto.response.SignUpConsentsResponse;
import com.healthram.domain.enrollment.dto.request.FamilyConsentOtpRequest;
import com.healthram.domain.enrollment.dto.request.FamilyEnrollmentRequest;
import com.healthram.domain.enrollment.dto.request.SelfEnrollmentRequest;
import com.healthram.domain.enrollment.dto.response.EnrollmentResponse;
import com.healthram.domain.enrollment.service.EnrollmentService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * "Create your profile" after OTP sign-in, when {@code nextStep} is {@code ONBOARDING} (screens
 * 1.7–1.16, 6.4–6.7). The app keeps the three steps on the phone and sends them together on Create
 * account; the PIN code is checked as it is typed with {@code GET /v1/service-areas/{pincode}}.
 */
@Tag(name = "Enrollment", description = "Patient sign-up: own profile and family members")
@RestController
@RequestMapping("/v1/enrollment")
@Validated
@RequiredArgsConstructor
@PreAuthorize("principal.consumer")
public class EnrollmentController {

  private final EnrollmentService enrollment;

  /**
   * Returns the consents step: the latest Terms of Use and Privacy Policy and the purposes, all
   * unticked.
   *
   * @param language the language to show; the account's if not given
   * @param user the signed-in consumer
   * @return the consents step
   */
  @Operation(
      operationId = "getSignUpConsents",
      summary = "Get the consents shown at sign-up",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({ErrorCode.VALIDATION_FAILED, ErrorCode.ACCESS_DENIED, ErrorCode.ACCOUNT_NOT_FOUND})
  @GetMapping("/consents")
  public SignUpConsentsResponse consents(
      @RequestParam(required = false) @Pattern(regexp = "[a-z]{2}") String language,
      @AuthenticationPrincipal AuthenticatedUser user) {
    return enrollment.consents(user, language);
  }

  /**
   * Creates the caller's own profile: about you, address and consents in one step.
   *
   * @param request the three steps
   * @param user the signed-in consumer
   * @param httpRequest the HTTP request, for client details
   * @return the profile; refresh the tokens to get the {@code patient} role
   */
  @Operation(
      operationId = "enrollSelf",
      summary = "Create my own patient profile",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({
    ErrorCode.VALIDATION_FAILED,
    ErrorCode.ACCESS_DENIED,
    ErrorCode.PROFILE_ALREADY_EXISTS,
    ErrorCode.GUARDIAN_REQUIRED,
    ErrorCode.GUARDIAN_NOT_ALLOWED,
    ErrorCode.ADDRESS_STATE_REQUIRED,
    ErrorCode.CONSENT_REQUIRED,
    ErrorCode.LEGAL_DOCUMENT_OUTDATED,
    ErrorCode.CONSENT_TEXT_OUTDATED
  })
  @PostMapping("/self")
  @ResponseStatus(HttpStatus.CREATED)
  public EnrollmentResponse enrollSelf(
      @Valid @RequestBody SelfEnrollmentRequest request,
      @AuthenticationPrincipal AuthenticatedUser user,
      HttpServletRequest httpRequest) {
    return enrollment.enrollSelf(request, user, ClientContext.from(httpRequest));
  }

  /**
   * Sends the consent OTP to a family member, or to the guardian of someone under 18.
   *
   * @param request the number and who agrees
   * @param user the signed-in consumer
   * @param httpRequest the HTTP request, for client details
   * @return where and until when the OTP was sent
   */
  @Operation(
      operationId = "sendFamilyConsentOtp",
      summary = "Send a family member the consent OTP",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({
    ErrorCode.VALIDATION_FAILED,
    ErrorCode.ACCESS_DENIED,
    ErrorCode.OTP_LOCKED,
    ErrorCode.OTP_RESEND_TOO_SOON,
    ErrorCode.RATE_LIMITED,
    ErrorCode.SERVICE_UNAVAILABLE
  })
  @PostMapping("/family/otp")
  public OtpSentResponse sendFamilyConsentOtp(
      @Valid @RequestBody FamilyConsentOtpRequest request,
      @AuthenticationPrincipal AuthenticatedUser user,
      HttpServletRequest httpRequest) {
    return enrollment.sendFamilyConsentOtp(request, user, ClientContext.from(httpRequest));
  }

  /**
   * Creates a family member's profile, after they (or their guardian) agreed with the OTP, and
   * links it to the caller.
   *
   * @param request the family member, the OTP and the consents
   * @param user the signed-in consumer
   * @param httpRequest the HTTP request, for client details
   * @return the profile; refresh the tokens to get the {@code caregiver} role
   */
  @Operation(
      operationId = "enrollFamilyMember",
      summary = "Add a family member's patient profile",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({
    ErrorCode.VALIDATION_FAILED,
    ErrorCode.ACCESS_DENIED,
    ErrorCode.GUARDIAN_REQUIRED,
    ErrorCode.GUARDIAN_NOT_ALLOWED,
    ErrorCode.PATIENT_MOBILE_REQUIRED,
    ErrorCode.ADDRESS_STATE_REQUIRED,
    ErrorCode.CONSENT_REQUIRED,
    ErrorCode.LEGAL_DOCUMENT_OUTDATED,
    ErrorCode.CONSENT_TEXT_OUTDATED,
    ErrorCode.INVALID_OTP,
    ErrorCode.OTP_EXPIRED,
    ErrorCode.OTP_LOCKED,
    ErrorCode.RATE_LIMITED
  })
  @PostMapping("/family")
  @ResponseStatus(HttpStatus.CREATED)
  public EnrollmentResponse enrollFamilyMember(
      @Valid @RequestBody FamilyEnrollmentRequest request,
      @AuthenticationPrincipal AuthenticatedUser user,
      HttpServletRequest httpRequest) {
    return enrollment.enrollFamilyMember(request, user, ClientContext.from(httpRequest));
  }
}
