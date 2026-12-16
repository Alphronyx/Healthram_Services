/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.reference.service;

import java.util.Optional;
import java.util.UUID;

import com.healthram.domain.reference.dto.request.SupportContactUpdateRequest;
import com.healthram.domain.reference.dto.response.SupportContactResponse;

/** The phone numbers patients can call (screens 1.2 and 1.4). */
public interface SupportContactService {

  /**
   * Returns the patients' helpline, if the apps should show it.
   *
   * @return the helpline; empty if it is not set up or turned off
   */
  Optional<SupportContactResponse> patientHelpline();

  /**
   * Sets the patients' helpline.
   *
   * @param request the number and hours
   * @param actorId the staff member making the change
   * @return the helpline as it now is
   */
  SupportContactResponse updatePatientHelpline(SupportContactUpdateRequest request, UUID actorId);
}
