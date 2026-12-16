/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.HealthRamException;
import com.healthram.common.util.IndianTime;
import com.healthram.domain.patient.dto.request.AllergyRequest;
import com.healthram.domain.patient.dto.request.HealthProfileRequest;
import com.healthram.domain.patient.dto.response.HealthProfileResponse;
import com.healthram.domain.patient.dto.response.HealthProfileResponse.AllergyItem;
import com.healthram.domain.patient.dto.response.HealthProfileResponse.ConditionItem;
import com.healthram.domain.patient.entity.AccountPatientAccess;
import com.healthram.domain.patient.entity.Allergy;
import com.healthram.domain.patient.entity.AllergyDeclaration;
import com.healthram.domain.patient.entity.Patient;
import com.healthram.domain.patient.entity.PatientCondition;
import com.healthram.domain.patient.entity.PregnancyStatus;
import com.healthram.domain.patient.enums.Gender;
import com.healthram.domain.patient.enums.PregnancyAnswer;
import com.healthram.domain.patient.enums.VerificationStatus;
import com.healthram.domain.patient.repository.AllergyDeclarationRepository;
import com.healthram.domain.patient.repository.AllergyRepository;
import com.healthram.domain.patient.repository.PatientConditionRepository;
import com.healthram.domain.patient.repository.PregnancyStatusRepository;
import com.healthram.domain.patient.service.HealthProfileService;
import com.healthram.domain.reference.dto.response.AllergenResponse;
import com.healthram.domain.reference.enums.AllergenKind;
import com.healthram.domain.reference.service.AllergenService;

import lombok.RequiredArgsConstructor;

/** {@link HealthProfileService} over the {@code patient} schema. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class HealthProfileServiceImpl implements HealthProfileService {

  private static final Pattern SPACES = Pattern.compile("\\s+");

  private final PatientAccessGuard guard;
  private final AllergyDeclarationRepository declarations;
  private final AllergyRepository allergies;
  private final PatientConditionRepository conditions;
  private final PregnancyStatusRepository pregnancies;
  private final AllergenService allergens;
  private final Clock clock;

  /** {@inheritDoc} */
  @Override
  public HealthProfileResponse healthProfile(UUID accountId, UUID patientId) {
    var link = guard.require(accountId, patientId, PatientAccessGuard.READ_HEALTH);
    return toResponse(guard.patient(patientId), link);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public HealthProfileResponse save(UUID accountId, UUID patientId, HealthProfileRequest answers) {
    var link = guard.require(accountId, patientId, PatientAccessGuard.ANSWER_HEALTH);
    var patient = guard.patientForUpdate(patientId);
    requirePregnancyAsked(answers, patient.getGender(), patient.getDateOfBirth());
    var now = clock.instant();

    var declaration =
        declarations.findById(patientId).orElseGet(() -> AllergyDeclaration.forPatient(patientId));
    declaration.answer(answers.hasAllergies(), accountId, now);
    declarations.save(declaration);

    replaceAllergies(patientId, wanted(answers.allergies()), accountId, now);
    replaceConditions(patientId, answers.conditionsText(), accountId, now);
    if (answers.pregnancy() != null) {
      replacePregnancy(patientId, answers.pregnancy(), accountId, now);
    }
    return toResponse(patient, link);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public void checkNewPatient(HealthProfileRequest answers, Gender gender, LocalDate dateOfBirth) {
    requirePregnancyAsked(answers, gender, dateOfBirth);
    wanted(answers.allergies());
  }

  private void requirePregnancyAsked(
      HealthProfileRequest answers, Gender gender, LocalDate dateOfBirth) {
    if (answers.pregnancy() != null && !isPregnancyAsked(gender, dateOfBirth)) {
      throw new HealthRamException(ErrorCode.VALIDATION_FAILED, "pregnancy not asked");
    }
  }

  /**
   * The allergies asked for, without duplicates, each with its kind. A list item takes the kind of
   * its allergen; an unknown allergen id is refused.
   */
  private Map<AllergyKey, WantedAllergy> wanted(List<AllergyRequest> requested) {
    var known =
        allergens.findByIds(
            requested.stream().map(AllergyRequest::allergenId).filter(Objects::nonNull).toList());
    var wanted = new LinkedHashMap<AllergyKey, WantedAllergy>();
    for (var item : requested) {
      AllergyKey key;
      AllergenKind kind;
      String text = null;
      if (item.isTyped()) {
        text = SPACES.matcher(item.freeText().strip()).replaceAll(" ");
        kind = item.category().typedKind();
        key = AllergyKey.typed(kind, text);
      } else {
        var allergen = known.get(item.allergenId());
        if (allergen == null) {
          throw new HealthRamException(ErrorCode.VALIDATION_FAILED, "unknown allergen");
        }
        kind = allergen.kind();
        key = AllergyKey.listed(allergen.id());
      }
      // Duplicates are merged silently: the first chip wins.
      wanted.putIfAbsent(key, new WantedAllergy(item.allergenId(), text, kind));
    }
    return wanted;
  }

  /**
   * Keeps what is still wanted, removes unchecked entries no longer wanted, adds the new ones. A
   * pharmacist-checked allergy is never removed from here; a ruled-out one does not count as
   * present, so naming it again records it again.
   */
  private void replaceAllergies(
      UUID patientId, Map<AllergyKey, WantedAllergy> wanted, UUID accountId, Instant now) {
    for (var current :
        allergies.findByPatientIdAndRemovedAtIsNullOrderByCreatedAtAscIdAsc(patientId)) {
      if (current.getVerification() == VerificationStatus.REFUTED) {
        continue;
      }
      var stillWanted = wanted.remove(AllergyKey.of(current)) != null;
      if (!stillWanted && current.isPatientReported()) {
        current.remove(now);
      }
    }
    for (var item : wanted.values()) {
      allergies.save(
          Allergy.report(patientId, item.allergenId(), item.freeText(), item.kind(), accountId));
    }
  }

  /**
   * The conditions box is one text: an unchanged text keeps its row; otherwise the unchecked rows
   * are removed and the new text added. Checked rows stay.
   */
  private void replaceConditions(UUID patientId, String text, UUID accountId, Instant now) {
    var kept = false;
    for (var current :
        conditions.findByPatientIdAndRemovedAtIsNullOrderByCreatedAtAscIdAsc(patientId)) {
      if (!current.isPatientReported()) {
        continue;
      }
      if (!kept && current.getDescription().equals(text)) {
        kept = true;
      } else {
        current.remove(now);
      }
    }
    if (text != null && !kept) {
      conditions.save(PatientCondition.report(patientId, text, accountId));
    }
  }

  /** A changed answer supersedes the current one; the same answer again changes nothing. */
  private void replacePregnancy(
      UUID patientId, PregnancyAnswer answer, UUID accountId, Instant now) {
    var current = pregnancies.findByPatientIdAndSupersededAtIsNull(patientId);
    if (current.map(c -> c.getStatus() == answer).orElse(false)) {
      return;
    }
    current.ifPresent(
        c -> {
          c.supersede(now);
          // Flushed first: inserts run before updates, and only one answer may be current.
          pregnancies.saveAndFlush(c);
        });
    pregnancies.save(PregnancyStatus.declare(patientId, answer, accountId, now));
  }

  /** The question is for women aged 18 and over. */
  private boolean isPregnancyAsked(Gender gender, LocalDate dateOfBirth) {
    return gender == Gender.FEMALE
        && dateOfBirth != null
        && !IndianTime.isMinor(dateOfBirth, clock);
  }

  private HealthProfileResponse toResponse(Patient patient, AccountPatientAccess link) {
    var patientId = patient.getId();
    var declaration = declarations.findById(patientId);
    var currentAllergies =
        allergies.findByPatientIdAndRemovedAtIsNullOrderByCreatedAtAscIdAsc(patientId).stream()
            .filter(a -> a.getVerification() != VerificationStatus.REFUTED)
            .toList();
    var names =
        allergens.findByIds(
            currentAllergies.stream()
                .map(Allergy::getAllergenId)
                .filter(Objects::nonNull)
                .toList());
    var currentConditions =
        conditions.findByPatientIdAndRemovedAtIsNullOrderByCreatedAtAscIdAsc(patientId).stream()
            .filter(c -> c.getVerification() != VerificationStatus.REFUTED)
            .map(
                c ->
                    new ConditionItem(
                        c.getId(), c.getDescription(), c.getIcd10Code(), c.getVerification()))
            .toList();
    return new HealthProfileResponse(
        declaration.isPresent(),
        declaration.map(AllergyDeclaration::getHasAllergies).orElse(null),
        currentAllergies.stream().map(a -> toItem(a, names)).toList(),
        currentConditions,
        isPregnancyAsked(patient.getGender(), patient.getDateOfBirth()),
        pregnancies
            .findByPatientIdAndSupersededAtIsNull(patientId)
            .map(PregnancyStatus::getStatus)
            .orElse(null),
        PatientAccessGuard.allows(link, PatientAccessGuard.ANSWER_HEALTH));
  }

  private static AllergyItem toItem(Allergy allergy, Map<UUID, AllergenResponse> names) {
    var name =
        allergy.getAllergenId() == null
            ? allergy.getFreeText()
            : names.get(allergy.getAllergenId()).name();
    return new AllergyItem(
        allergy.getId(),
        allergy.getAllergenId(),
        name,
        allergy.getKind(),
        allergy.getVerification());
  }

  /** An allergy to record: a list item, or typed text with the kind of its tab. */
  private record WantedAllergy(UUID allergenId, String freeText, AllergenKind kind) {}

  /**
   * What makes two allergies the same: the same allergen, or the same typed text (ignoring case and
   * spacing) of the same kind.
   */
  private record AllergyKey(UUID allergenId, AllergenKind kind, String text) {

    static AllergyKey listed(UUID allergenId) {
      return new AllergyKey(allergenId, null, null);
    }

    static AllergyKey typed(AllergenKind kind, String text) {
      return new AllergyKey(
          null, kind, SPACES.matcher(text.strip()).replaceAll(" ").toLowerCase(Locale.ROOT));
    }

    static AllergyKey of(Allergy allergy) {
      return allergy.getAllergenId() != null
          ? listed(allergy.getAllergenId())
          : typed(allergy.getKind(), allergy.getFreeText());
    }
  }
}
