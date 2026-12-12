/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.pharmacy.service;

import com.healthram.common.exception.HealthRamException;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.common.web.ClientContext;
import com.healthram.domain.pharmacy.dto.request.PharmacyApplicationRequest;
import com.healthram.domain.pharmacy.dto.response.PharmacyApplicationResponse;

/** How a partner pharmacy, and its owner's account, come into being. */
public interface PharmacyOnboardingService {

  /**
   * Creates a pharmacy application and its owner's staff account (pending, role {@code
   * pharmacy_owner} at this pharmacy), and sends the owner an invitation. The owner then signs in,
   * sets up the authenticator and completes the onboarding screens; operations approves the
   * pharmacy separately (9.5).
   *
   * @param request the pharmacy and its owner
   * @param actor the operations user
   * @param client the client
   * @return the application
   * @throws HealthRamException with {@code PINCODE_NOT_SERVICEABLE} or {@code STAFF_ACCOUNT_EXISTS}
   */
  PharmacyApplicationResponse apply(
      PharmacyApplicationRequest request, AuthenticatedUser actor, ClientContext client);
}
