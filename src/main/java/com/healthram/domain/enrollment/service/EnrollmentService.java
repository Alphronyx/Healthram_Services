/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.enrollment.service;

import com.healthram.common.exception.HealthRamException;
import com.healthram.common.exception.RateLimitExceededException;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.common.web.ClientContext;
import com.healthram.domain.auth.dto.response.OtpSentResponse;
import com.healthram.domain.consent.dto.response.SignUpConsentsResponse;
import com.healthram.domain.enrollment.dto.request.FamilyConsentOtpRequest;
import com.healthram.domain.enrollment.dto.request.FamilyEnrollmentRequest;
import com.healthram.domain.enrollment.dto.request.SelfEnrollmentRequest;
import com.healthram.domain.enrollment.dto.response.EnrollmentResponse;

/**
 * Patient sign-up after OTP sign-in (Flow B): the account holder's own profile, or a family
 * member's with their OTP consent. Each profile is created in one transaction, or not at all.
 */
public interface EnrollmentService {

  /**
   * Returns what the consents step shows.
   *
   * @param user the signed-in consumer
   * @param languageCode the language to show the documents in; the account's if not given
   * @return the latest Terms of Use and Privacy Policy and the sign-up purposes
   */
  SignUpConsentsResponse consents(AuthenticatedUser user, String languageCode);

  /**
   * Creates the account holder's own profile and grants the account the {@code patient} role.
   *
   * @param request the three steps
   * @param user the signed-in consumer
   * @param client the client
   * @return the profile
   * @throws HealthRamException with {@code PROFILE_ALREADY_EXISTS}, {@code GUARDIAN_REQUIRED},
   *     {@code ADDRESS_STATE_REQUIRED}, {@code CONSENT_REQUIRED} or {@code LEGAL_DOCUMENT_OUTDATED}
   */
  EnrollmentResponse enrollSelf(
      SelfEnrollmentRequest request, AuthenticatedUser user, ClientContext client);

  /**
   * Sends a consent OTP to a family member, or to the guardian of someone under 18.
   *
   * @param request the number and who agrees
   * @param user the signed-in consumer
   * @param client the client
   * @return where and until when the OTP was sent
   * @throws RateLimitExceededException with {@code OTP_LOCKED}, {@code OTP_RESEND_TOO_SOON} or
   *     {@code RATE_LIMITED}
   */
  OtpSentResponse sendFamilyConsentOtp(
      FamilyConsentOtpRequest request, AuthenticatedUser user, ClientContext client);

  /**
   * Checks everything that can be checked first, verifies the family member's (or guardian's) OTP,
   * then creates the profile, links it to the account and grants the account the {@code caregiver}
   * role.
   *
   * @param request the family member, the OTP and the consents
   * @param user the signed-in consumer
   * @param client the client
   * @return the profile
   * @throws HealthRamException with {@code GUARDIAN_REQUIRED}, {@code GUARDIAN_NOT_ALLOWED}, {@code
   *     PATIENT_MOBILE_REQUIRED}, {@code ADDRESS_STATE_REQUIRED}, {@code CONSENT_REQUIRED}, {@code
   *     LEGAL_DOCUMENT_OUTDATED}, {@code INVALID_OTP} or {@code OTP_EXPIRED}
   */
  EnrollmentResponse enrollFamilyMember(
      FamilyEnrollmentRequest request, AuthenticatedUser user, ClientContext client);
}
