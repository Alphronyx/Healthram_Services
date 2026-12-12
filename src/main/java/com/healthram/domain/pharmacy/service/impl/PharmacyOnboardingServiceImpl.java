/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.pharmacy.service.impl;

import java.time.Clock;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.HealthRamException;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.common.security.RoleGrant;
import com.healthram.common.web.ClientContext;
import com.healthram.domain.auth.model.NewStaffAccount;
import com.healthram.domain.auth.service.StaffAccountService;
import com.healthram.domain.pharmacy.dto.request.PharmacyApplicationRequest;
import com.healthram.domain.pharmacy.dto.response.PharmacyApplicationResponse;
import com.healthram.domain.pharmacy.entity.Pharmacy;
import com.healthram.domain.pharmacy.entity.PharmacyStaff;
import com.healthram.domain.pharmacy.enums.StaffPosition;
import com.healthram.domain.pharmacy.repository.PharmacyRepository;
import com.healthram.domain.pharmacy.repository.PharmacyStaffRepository;
import com.healthram.domain.pharmacy.service.PharmacyOnboardingService;
import com.healthram.domain.reference.service.ServiceAreaService;

import lombok.RequiredArgsConstructor;

/** Creates pharmacy applications and their owners' accounts in one transaction. */
@Service
@RequiredArgsConstructor
@Transactional
public class PharmacyOnboardingServiceImpl implements PharmacyOnboardingService {

  private final PharmacyRepository pharmacies;
  private final PharmacyStaffRepository staff;
  private final StaffAccountService staffAccounts;
  private final ServiceAreaService serviceAreas;
  private final Clock clock;

  /** {@inheritDoc} */
  @Override
  public PharmacyApplicationResponse apply(
      PharmacyApplicationRequest request, AuthenticatedUser actor, ClientContext client) {
    if (!serviceAreas.isServiceable(request.pincode())) {
      throw new HealthRamException(ErrorCode.PINCODE_NOT_SERVICEABLE);
    }
    var ownerMobile = PharmacyTeamServiceImpl.mobile(request.ownerMobileNumber());
    var ownerEmail = request.ownerEmail().strip();
    var pharmacy =
        pharmacies.saveAndFlush(
            Pharmacy.apply(
                request.pharmacyName().strip(),
                request.ownerName().strip(),
                ownerMobile,
                ownerEmail,
                request.addressLine().strip(),
                request.city().strip(),
                request.state().strip(),
                request.pincode()));
    var owner =
        staffAccounts.create(
            new NewStaffAccount(
                ownerEmail,
                ownerMobile,
                request.ownerName().strip(),
                PharmacyTeamServiceImpl.language(request.ownerLanguage()),
                Set.of(new RoleGrant(StaffPosition.OWNER.role(), pharmacy.getId()))),
            actor,
            client);
    var member =
        staff.save(
            PharmacyStaff.join(
                pharmacy.getId(), owner.id(), StaffPosition.OWNER.dbValue(), clock.instant()));
    return new PharmacyApplicationResponse(
        pharmacy.getId(),
        pharmacy.getPharmacyCode(),
        pharmacy.getStatus(),
        PharmacyTeamServiceImpl.toResponse(member, StaffPosition.OWNER, owner, null));
  }
}
