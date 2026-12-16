/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.consent.service;

import java.util.UUID;

import com.healthram.common.exception.HealthRamException;
import com.healthram.domain.consent.dto.command.ConsentChange;
import com.healthram.domain.consent.dto.command.ConsentGrant;
import com.healthram.domain.consent.dto.request.ConsentChoicesRequest;
import com.healthram.domain.consent.dto.response.LegalDocumentPdf;
import com.healthram.domain.consent.dto.response.LegalDocumentResponse;
import com.healthram.domain.consent.dto.response.PatientConsentsResponse;
import com.healthram.domain.consent.dto.response.RecordedConsents;
import com.healthram.domain.consent.dto.response.SignUpConsentsResponse;
import com.healthram.domain.consent.enums.ConsentKind;
import com.healthram.domain.consent.enums.LegalDocumentType;

/**
 * Consents and the legal documents they refer to (BR-ENR-004, BR-GAP-031). The ledger is
 * append-only: every decision is a new row, with its date, time and evidence.
 */
public interface ConsentService {

  /**
   * Returns what the consents step shows: the latest Terms of Use and Privacy Policy and the
   * sign-up purposes.
   *
   * @param languageCode the patient's language; English is used where a document is not translated
   * @return the consents step
   */
  SignUpConsentsResponse signUpConsents(String languageCode);

  /**
   * Returns the latest published version of a legal text, for the Terms of Use and Privacy Policy
   * screens (1.5, 1.6) and the family consent text (1.16).
   *
   * @param type which text
   * @param languageCode the language wanted; English is used where the text is not translated
   * @return the version, with its full text
   */
  LegalDocumentResponse latestDocument(LegalDocumentType type, String languageCode);

  /**
   * Returns one version of a legal text, current or not: for the PDF, and for showing a patient the
   * exact version they agreed to.
   *
   * @param documentId the version
   * @return the version, with its full text
   */
  LegalDocumentResponse document(UUID documentId);

  /**
   * Renders one version of a legal text as a PDF.
   *
   * @param documentId the version
   * @return the PDF, its file name and the text's hash
   */
  LegalDocumentPdf pdf(UUID documentId);

  /**
   * Checks the patient's choices before anything is written: the Terms of Use and Privacy Policy
   * accepted in their latest versions, every required purpose ticked, no unknown purpose, and the
   * latest wording of every purpose shown.
   *
   * @param choices the choices
   * @throws HealthRamException with {@code CONSENT_REQUIRED}, {@code LEGAL_DOCUMENT_OUTDATED},
   *     {@code CONSENT_TEXT_OUTDATED} or {@code VALIDATION_FAILED}
   */
  void checkSignUpChoices(ConsentChoicesRequest choices);

  /**
   * Checks the choices again and writes one ledger row per consent: the Terms of Use, the Privacy
   * Policy, every sign-up purpose (granted or declined) and the relationship consents. Joins the
   * caller's transaction.
   *
   * @param grant the consents
   * @return the ledger rows written
   * @throws HealthRamException as {@link #checkSignUpChoices}
   */
  RecordedConsents record(ConsentGrant grant);

  /**
   * Returns a patient's consents for Account &gt; Privacy and my data: each purpose with its latest
   * wording and current decision, and the legal versions accepted. The caller checks who may see
   * them.
   *
   * @param patientId the patient
   * @param languageCode the patient's language; English where a wording is not translated
   * @return the consents
   */
  PatientConsentsResponse patientConsents(UUID patientId, String languageCode);

  /**
   * Turns one purpose on or off, with effect from now: a new ledger row, unless the decision is
   * already the same. The caller checks who may decide. Joins the caller's transaction.
   *
   * @param change the decision
   * @throws HealthRamException with {@code VALIDATION_FAILED} for a purpose that is not on the
   *     consents step or a missing wording, {@code CONSENT_TEXT_OUTDATED} if the wording shown is
   *     not the latest, or {@code REQUIRED_CONSENT_LOCKED} to withdraw a required purpose
   */
  void changePurpose(ConsentChange change);

  /**
   * Reports whether a patient's current decision on a consent is to grant it. Read before every use
   * that depends on it, such as a WhatsApp reminder, so a withdrawal applies at once.
   *
   * @param patientId the patient
   * @param kind the consent
   * @return {@code true} if granted; {@code false} if withdrawn, declined or never asked
   */
  boolean isGranted(UUID patientId, ConsentKind kind);
}
