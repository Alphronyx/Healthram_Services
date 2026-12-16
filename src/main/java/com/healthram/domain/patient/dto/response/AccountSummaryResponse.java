/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.response;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.healthram.domain.patient.enums.AccountState;
import com.healthram.domain.patient.enums.LinkScope;
import com.healthram.domain.patient.enums.NotificationChannel;
import com.healthram.domain.patient.enums.TextSize;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The Account screen (5.1) for one patient, in one call: the header card, the health chips and the
 * one-line summaries under each settings row.
 *
 * @param patientId the patient
 * @param fullName the patient's name
 * @param mobileNumber the patient's number, masked; omitted for a patient without a phone
 * @param age the age in whole years
 * @param accountState the badge on the header card, for example {@code ACTIVE}
 * @param allergies the allergy chips, by name
 * @param conditions the condition chips
 * @param currentMedicinesCount how many current medicines are saved
 * @param languageCode the language of the app and messages, for example {@code en}
 * @param textSize the text size (Accessibility row)
 * @param highContrast high contrast on (Accessibility row)
 * @param screenReaderLabels screen-reader labels on (Accessibility row)
 * @param notificationChannels the channels messages can reach the patient on now, for the
 *     Notifications row ("App, SMS and WhatsApp"): every main channel in use, and SMS when it is
 *     the backup
 * @param addressCount how many saved addresses (Saved addresses row)
 * @param caregivers the other accounts that may act for the patient (Caregiver access row); omitted
 *     unless the caller may manage the patient's consents
 * @param canEdit {@code true} if the caller may edit the profile and settings
 */
public record AccountSummaryResponse(
    UUID patientId,
    @Schema(example = "Kamala Iyer") String fullName,
    @Schema(example = "+91******3210") String mobileNumber,
    @Schema(example = "68") int age,
    AccountState accountState,
    List<String> allergies,
    List<String> conditions,
    int currentMedicinesCount,
    @Schema(example = "en") String languageCode,
    TextSize textSize,
    boolean highContrast,
    boolean screenReaderLabels,
    List<NotificationChannel> notificationChannels,
    int addressCount,
    List<Caregiver> caregivers,
    boolean canEdit) {

  /** Makes the lists immutable. */
  public AccountSummaryResponse {
    allergies = List.copyOf(allergies);
    conditions = List.copyOf(conditions);
    notificationChannels = List.copyOf(notificationChannels);
    caregivers = caregivers == null ? null : List.copyOf(caregivers);
  }

  /**
   * Another account that may act for the patient.
   *
   * @param accountId the account
   * @param name the account holder's name; omitted if they have not given one
   * @param relationship how they are related, for example {@code son}
   * @param scope what they may do
   */
  @Schema(name = "AccountSummaryCaregiver", description = "Another account that may act")
  public record Caregiver(
      UUID accountId,
      @Schema(example = "Ravi Iyer") String name,
      @Schema(example = "son") String relationship,
      Set<LinkScope> scope) {

    /** Makes the scope immutable. */
    public Caregiver {
      scope = Set.copyOf(scope);
    }
  }
}
