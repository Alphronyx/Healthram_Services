/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.HealthRamException;
import com.healthram.domain.medicine.dto.response.MedicineResponse;
import com.healthram.domain.medicine.service.MedicineService;
import com.healthram.domain.patient.dto.request.CurrentMedicineRequest;
import com.healthram.domain.patient.dto.request.CurrentMedicinesRequest;
import com.healthram.domain.patient.dto.response.CurrentMedicinesResponse;
import com.healthram.domain.patient.dto.response.CurrentMedicinesResponse.MedicineItem;
import com.healthram.domain.patient.entity.AccountPatientAccess;
import com.healthram.domain.patient.entity.MedicineDeclaration;
import com.healthram.domain.patient.entity.SelfReportedMedicine;
import com.healthram.domain.patient.entity.SelfReportedMedicine.Dose;
import com.healthram.domain.patient.enums.MedicineSource;
import com.healthram.domain.patient.repository.MedicineDeclarationRepository;
import com.healthram.domain.patient.repository.SelfReportedMedicineRepository;
import com.healthram.domain.patient.service.CurrentMedicinesService;

import lombok.RequiredArgsConstructor;

/** {@link CurrentMedicinesService} over {@code patient.self_reported_medicine}. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CurrentMedicinesServiceImpl implements CurrentMedicinesService {

  private final PatientAccessGuard guard;
  private final MedicineDeclarationRepository declarations;
  private final SelfReportedMedicineRepository reported;
  private final MedicineService catalogue;
  private final Clock clock;

  /** {@inheritDoc} */
  @Override
  public CurrentMedicinesResponse currentMedicines(UUID accountId, UUID patientId) {
    var link = guard.require(accountId, patientId, PatientAccessGuard.READ_HEALTH);
    guard.patient(patientId);
    return toResponse(patientId, link);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public CurrentMedicinesResponse save(
      UUID accountId, UUID patientId, CurrentMedicinesRequest answers) {
    var link = guard.require(accountId, patientId, PatientAccessGuard.ANSWER_HEALTH);
    // Locked, so two phones saving at once cannot both add the same medicine.
    guard.patientForUpdate(patientId);
    var now = clock.instant();

    var declaration =
        declarations.findById(patientId).orElseGet(() -> MedicineDeclaration.forPatient(patientId));
    declaration.answer(answers.takesMedicines(), accountId, now);
    declarations.save(declaration);

    replaceMedicines(patientId, wanted(answers.medicines()), accountId, now);
    return toResponse(patientId, link);
  }

  /** {@inheritDoc} */
  @Override
  public void checkNewPatient(CurrentMedicinesRequest answers) {
    wanted(answers.medicines());
  }

  /**
   * The medicines asked for, without duplicates: the first entry of the same medicine wins. An
   * unknown catalogue id is refused.
   */
  private Map<MedicineKey, WantedMedicine> wanted(List<CurrentMedicineRequest> requested) {
    var ids =
        requested.stream()
            .map(CurrentMedicineRequest::medicineId)
            .filter(Objects::nonNull)
            .distinct()
            .toList();
    var known = catalogue.findByIds(ids);
    if (known.size() != ids.size()) {
      throw new HealthRamException(ErrorCode.VALIDATION_FAILED, "unknown medicine");
    }
    var wanted = new LinkedHashMap<MedicineKey, WantedMedicine>();
    for (var item : requested) {
      var name = item.typedName();
      var dose =
          new Dose(
              item.morning(), item.afternoon(), item.night(), item.foodTiming(), item.quantity());
      wanted.putIfAbsent(
          MedicineKey.of(item.medicineId(), name),
          new WantedMedicine(item.medicineId(), name, dose));
    }
    return wanted;
  }

  /**
   * Keeps what is unchanged; removes unchecked medicines that are left out or changed; adds the new
   * and changed ones. A medicine a pharmacist has checked is never changed from here, and a wanted
   * entry for it is dropped. Ruled-out and replaced medicines are not current, so naming one again
   * records it again.
   */
  private void replaceMedicines(
      UUID patientId, Map<MedicineKey, WantedMedicine> wanted, UUID accountId, Instant now) {
    for (var current :
        reported.findByPatientIdAndRemovedAtIsNullOrderByCreatedAtAscIdAsc(patientId)) {
      if (!current.isCurrent()) {
        continue;
      }
      var key = MedicineKey.of(current.getMedicineId(), current.getNameWritten());
      if (!current.isPatientReported()) {
        wanted.remove(key);
        continue;
      }
      var item = wanted.get(key);
      if (item != null && item.dose().equals(current.dose())) {
        wanted.remove(key);
      } else {
        current.remove(now);
      }
    }
    for (var item : wanted.values()) {
      reported.save(
          SelfReportedMedicine.report(
              patientId,
              item.medicineId(),
              item.name(),
              item.dose(),
              MedicineSource.TYPED,
              accountId));
    }
  }

  private CurrentMedicinesResponse toResponse(UUID patientId, AccountPatientAccess link) {
    var declaration = declarations.findById(patientId);
    var current =
        reported.findByPatientIdAndRemovedAtIsNullOrderByCreatedAtAscIdAsc(patientId).stream()
            .filter(SelfReportedMedicine::isCurrent)
            .toList();
    var names =
        catalogue.findByIds(
            current.stream()
                .map(SelfReportedMedicine::getMedicineId)
                .filter(Objects::nonNull)
                .toList());
    var accountId = link.getAccountId();
    return new CurrentMedicinesResponse(
        declaration.isPresent(),
        declaration.map(MedicineDeclaration::isTakesMedicines).orElse(null),
        current.stream().map(m -> toItem(m, names, accountId)).toList(),
        PatientAccessGuard.allows(link, PatientAccessGuard.ANSWER_HEALTH));
  }

  private static MedicineItem toItem(
      SelfReportedMedicine medicine, Map<UUID, MedicineResponse> names, UUID accountId) {
    var catalogued = medicine.getMedicineId() == null ? null : names.get(medicine.getMedicineId());
    var dose = medicine.dose();
    return new MedicineItem(
        medicine.getId(),
        medicine.getMedicineId(),
        catalogued == null ? medicine.getNameWritten() : catalogued.name(),
        catalogued == null ? null : catalogued.strength(),
        catalogued == null ? null : catalogued.dosageFormName(),
        dose.morning(),
        dose.afternoon(),
        dose.night(),
        dose.pattern(),
        dose.foodTiming(),
        dose.quantity(),
        medicine.getVerification(),
        medicine.getSource(),
        accountId.equals(medicine.getAddedBy()));
  }

  /** A medicine to record: from the catalogue, or a typed name. */
  private record WantedMedicine(UUID medicineId, String name, Dose dose) {}

  /**
   * What makes two medicines the same: the same catalogue medicine, or the same typed name ignoring
   * case and spacing.
   */
  private record MedicineKey(UUID medicineId, String name) {

    static MedicineKey of(UUID medicineId, String name) {
      return medicineId != null
          ? new MedicineKey(medicineId, null)
          : new MedicineKey(null, name.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT));
    }
  }
}
