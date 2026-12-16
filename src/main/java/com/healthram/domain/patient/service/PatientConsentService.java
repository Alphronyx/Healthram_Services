/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.service;

import java.util.UUID;

import com.healthram.common.exception.HealthRamException;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.common.web.ClientContext;
import com.healthram.domain.consent.dto.response.PatientConsentsResponse;
import com.healthram.domain.consent.enums.ConsentKind;
import com.healthram.domain.patient.dto.request.ConsentChangeRequest;

/**
 * Account &gt; Privacy and my data: a patient's consents, seen and changed by the patient's own
 * login or a login holding MANAGE_CONSENT (a guardian, for a child). Lives in the patient domain
 * because it needs the patient's links; the ledger stays in the consent domain.
 */
public interface PatientConsentService {

  /**
   * Returns the patient's consents, in the patient's language.
   *
   * @param accountId the signed-in consumer
   * @param patientId the patient
   * @return the consents
   * @throws HealthRamException with {@code RESOURCE_NOT_FOUND} if not linked, {@code ACCESS_DENIED}
   *     without MANAGE_CONSENT
   */
  PatientConsentsResponse consents(UUID accountId, UUID patientId);

  /**
   * Turns one purpose on or off, with effect at once. Withdrawing is as easy as giving (DPDP Act
   * 2023 s.6(4)); a required purpose can only be withdrawn by closing the account.
   *
   * @param user the signed-in consumer, recorded as who decided
   * @param patientId the patient
   * @param kind the purpose
   * @param change on or off, and the wording shown
   * @param client the client, for the evidence
   * @return the consents as now recorded
   * @throws HealthRamException with {@code VALIDATION_FAILED}, {@code CONSENT_TEXT_OUTDATED},
   *     {@code REQUIRED_CONSENT_LOCKED}, {@code RESOURCE_NOT_FOUND} or {@code ACCESS_DENIED}
   */
  PatientConsentsResponse change(
      AuthenticatedUser user,
      UUID patientId,
      ConsentKind kind,
      ConsentChangeRequest change,
      ClientContext client);
}
