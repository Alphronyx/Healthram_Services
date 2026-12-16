/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.service.impl;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.HealthRamException;
import com.healthram.common.util.PhoneNumbers;
import com.healthram.domain.patient.dto.request.AddressRequest;
import com.healthram.domain.patient.dto.response.AddressResponse;
import com.healthram.domain.patient.entity.Address;
import com.healthram.domain.patient.entity.Patient;
import com.healthram.domain.patient.mapper.AddressMapper;
import com.healthram.domain.patient.repository.AddressRepository;
import com.healthram.domain.patient.service.AddressService;

import lombok.RequiredArgsConstructor;

/**
 * Implements {@link AddressService}. Every change locks the patient row first, so two phones
 * changing the same patient's addresses cannot leave two defaults or pass the limit together.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class AddressServiceImpl implements AddressService {

  private final PatientAccessGuard guard;
  private final AddressRepository addresses;
  private final AddressAreaResolver areas;
  private final Clock clock;

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public List<AddressResponse> list(UUID accountId, UUID patientId) {
    guard.require(accountId, patientId, PatientAccessGuard.READ_HEALTH);
    guard.patient(patientId);
    return live(patientId);
  }

  /** {@inheritDoc} */
  @Override
  public AddressResponse add(UUID accountId, UUID patientId, AddressRequest request) {
    var patient = lockForChange(accountId, patientId);
    var count = addresses.countByPatientIdAndDeletedAtIsNull(patientId);
    if (count >= MAX_ADDRESSES) {
      throw new HealthRamException(ErrorCode.ADDRESS_LIMIT_REACHED, "address limit", MAX_ADDRESSES);
    }
    var state = areas.resolve(request).state();
    var address =
        Address.create(
            patientId,
            request,
            patient.getFullName(),
            defaultMobile(patient, request),
            state,
            count == 0);
    return AddressMapper.toResponse(addresses.saveAndFlush(address));
  }

  /** {@inheritDoc} */
  @Override
  public AddressResponse update(
      UUID accountId, UUID patientId, UUID addressId, AddressRequest request) {
    var patient = lockForChange(accountId, patientId);
    var address = find(patientId, addressId);
    var state = areas.resolve(request).state();
    // With no number on the form the address keeps the one it had.
    address.update(request, patient.getFullName(), address.getRecipientMobile(), state);
    return AddressMapper.toResponse(addresses.saveAndFlush(address));
  }

  /** {@inheritDoc} */
  @Override
  public List<AddressResponse> makeDefault(UUID accountId, UUID patientId, UUID addressId) {
    lockForChange(accountId, patientId);
    var chosen = find(patientId, addressId);
    if (!chosen.isDefault()) {
      addresses
          .findFirstByPatientIdAndIsDefaultTrueAndDeletedAtIsNull(patientId)
          .ifPresent(
              old -> {
                old.markDefault(false);
                // Flushed first: the database allows one default per patient at any moment.
                addresses.saveAndFlush(old);
              });
      chosen.markDefault(true);
      addresses.saveAndFlush(chosen);
    }
    return live(patientId);
  }

  /** {@inheritDoc} */
  @Override
  public void remove(UUID accountId, UUID patientId, UUID addressId) {
    lockForChange(accountId, patientId);
    var address = find(patientId, addressId);
    if (address.isDefault()) {
      throw new HealthRamException(ErrorCode.DEFAULT_ADDRESS_REMOVAL);
    }
    address.remove(clock.instant());
    addresses.save(address);
  }

  private Patient lockForChange(UUID accountId, UUID patientId) {
    guard.require(accountId, patientId, PatientAccessGuard.MANAGE_ADDRESSES);
    return guard.patientForUpdate(patientId);
  }

  private Address find(UUID patientId, UUID addressId) {
    return addresses
        .findByIdAndPatientIdAndDeletedAtIsNull(addressId, patientId)
        .orElseThrow(() -> new HealthRamException(ErrorCode.RESOURCE_NOT_FOUND));
  }

  private List<AddressResponse> live(UUID patientId) {
    return addresses
        .findByPatientIdAndDeletedAtIsNullOrderByIsDefaultDescCreatedAtAsc(patientId)
        .stream()
        .map(AddressMapper::toResponse)
        .toList();
  }

  /**
   * The number the delivery person calls: the one on the form, else the patient's own, else the one
   * on the default address (the account holder's, for a patient without a phone).
   */
  private String defaultMobile(Patient patient, AddressRequest request) {
    if (request.recipientMobile() != null) {
      return PhoneNumbers.require(request.recipientMobile());
    }
    if (patient.getMobileE164() != null) {
      return patient.getMobileE164();
    }
    return addresses
        .findFirstByPatientIdAndIsDefaultTrueAndDeletedAtIsNull(patient.getId())
        .map(Address::getRecipientMobile)
        .orElseThrow(() -> new HealthRamException(ErrorCode.PATIENT_MOBILE_REQUIRED));
  }
}
