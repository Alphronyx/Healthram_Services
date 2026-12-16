/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.command;

import java.util.Objects;
import java.util.UUID;

import com.healthram.domain.consent.dto.command.ConsentGrant;
import com.healthram.domain.consent.dto.request.ConsentChoicesRequest;
import com.healthram.domain.patient.dto.request.AddressRequest;
import com.healthram.domain.patient.dto.request.CurrentMedicinesRequest;
import com.healthram.domain.patient.dto.request.GuardianRequest;
import com.healthram.domain.patient.dto.request.HealthProfileRequest;
import com.healthram.domain.patient.dto.request.PersonalDetailsRequest;
import com.healthram.domain.patient.enums.Relationship;

/**
 * Creates a patient profile and links it to the signed-in account: the account holder's own
 * profile, or a family member's after they (or, under 18, their guardian) consented by OTP.
 *
 * @param accountId the signed-in consumer account
 * @param accountLanguage the account's language, used when the person states none
 * @param accountMobileE164 the account's mobile number, for messages to the account holder
 * @param relationship how the account holder is related to the patient
 * @param person about the patient
 * @param patientMobileE164 the patient's own mobile number in E.164 form; for the account holder,
 *     the sign-in number; {@code null} for a child without a phone
 * @param recipientMobileE164 who the delivery person calls: the patient's number, or the account
 *     holder's when the patient has none
 * @param address the delivery address
 * @param guardian the guardian of a patient under 18; {@code null} otherwise
 * @param consents the patient's consent choices
 * @param evidence how the consents were captured
 * @param healthProfile the 1.10 answers (allergies, conditions, pregnancy); {@code null} if skipped
 * @param currentMedicines the 1.11 answers; {@code null} if skipped
 */
public record PatientRegistration(
    UUID accountId,
    String accountLanguage,
    String accountMobileE164,
    Relationship relationship,
    PersonalDetailsRequest person,
    String patientMobileE164,
    String recipientMobileE164,
    AddressRequest address,
    GuardianRequest guardian,
    ConsentChoicesRequest consents,
    ConsentGrant.Evidence evidence,
    HealthProfileRequest healthProfile,
    CurrentMedicinesRequest currentMedicines) {

  /** Checks the arguments that every registration has. */
  public PatientRegistration {
    Objects.requireNonNull(accountId, "accountId");
    Objects.requireNonNull(accountMobileE164, "accountMobileE164");
    Objects.requireNonNull(relationship, "relationship");
    Objects.requireNonNull(person, "person");
    Objects.requireNonNull(recipientMobileE164, "recipientMobileE164");
    Objects.requireNonNull(address, "address");
    Objects.requireNonNull(consents, "consents");
    Objects.requireNonNull(evidence, "evidence");
  }

  /**
   * Reports whether this is the account holder's own profile.
   *
   * @return {@code true} for {@link Relationship#SELF}
   */
  public boolean isSelf() {
    return relationship == Relationship.SELF;
  }

  /**
   * Returns the same registration with the OTP that proved the consenting person's phone.
   *
   * @param challengeId the verified OTP challenge
   * @return the registration
   */
  public PatientRegistration withConsentOtp(UUID challengeId) {
    return new PatientRegistration(
        accountId,
        accountLanguage,
        accountMobileE164,
        relationship,
        person,
        patientMobileE164,
        recipientMobileE164,
        address,
        guardian,
        consents,
        evidence.withOtp(challengeId),
        healthProfile,
        currentMedicines);
  }

  /** Returns a description without personal data, so it cannot leak into logs. */
  @Override
  public String toString() {
    return "PatientRegistration[relationship=" + relationship + ", " + address + "]";
  }
}
