/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.consent.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.HealthRamException;
import com.healthram.domain.consent.config.LegalDocumentProperties;
import com.healthram.domain.consent.dto.command.ConsentChange;
import com.healthram.domain.consent.dto.command.ConsentGrant;
import com.healthram.domain.consent.dto.request.ConsentChoicesRequest;
import com.healthram.domain.consent.dto.response.ConsentOptionResponse;
import com.healthram.domain.consent.dto.response.LegalDocumentPdf;
import com.healthram.domain.consent.dto.response.LegalDocumentResponse;
import com.healthram.domain.consent.dto.response.LegalDocumentSummary;
import com.healthram.domain.consent.dto.response.LegalSection;
import com.healthram.domain.consent.dto.response.PatientConsentsResponse;
import com.healthram.domain.consent.dto.response.PurposeConsentResponse;
import com.healthram.domain.consent.dto.response.RecordedConsents;
import com.healthram.domain.consent.dto.response.SignUpConsentsResponse;
import com.healthram.domain.consent.entity.ConsentLedgerEntry;
import com.healthram.domain.consent.entity.ConsentType;
import com.healthram.domain.consent.entity.ConsentTypeText;
import com.healthram.domain.consent.entity.CurrentConsent;
import com.healthram.domain.consent.entity.LegalDocument;
import com.healthram.domain.consent.enums.ConsentKind;
import com.healthram.domain.consent.enums.LegalDocumentType;
import com.healthram.domain.consent.repository.ConsentLedgerRepository;
import com.healthram.domain.consent.repository.ConsentTypeRepository;
import com.healthram.domain.consent.repository.ConsentTypeTextRepository;
import com.healthram.domain.consent.repository.CurrentConsentRepository;
import com.healthram.domain.consent.repository.LegalDocumentRepository;
import com.healthram.domain.consent.service.ConsentService;

import lombok.RequiredArgsConstructor;

/**
 * {@link ConsentService} over {@code consent.consent_type}, its texts, {@code legal_document} and
 * the ledger.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ConsentServiceImpl implements ConsentService {

  private static final String FALLBACK_LANGUAGE = "en";

  private static final TypeReference<List<LegalSection>> SECTIONS = new TypeReference<>() {};

  private final ConsentTypeRepository consentTypes;
  private final ConsentTypeTextRepository consentTexts;
  private final CurrentConsentRepository currentConsents;
  private final LegalDocumentRepository legalDocuments;
  private final ConsentLedgerRepository ledger;
  private final LegalDocumentProperties legalDocumentProperties;
  private final LegalDocumentPdfRenderer pdfRenderer;
  private final ObjectMapper objectMapper;
  private final Clock clock;

  /** {@inheritDoc} */
  @Override
  public SignUpConsentsResponse signUpConsents(String languageCode) {
    return new SignUpConsentsResponse(
        summary(latest(LegalDocumentType.TERMS, languageCode)),
        summary(latest(LegalDocumentType.PRIVACY, languageCode)),
        options(languageCode));
  }

  /** {@inheritDoc} */
  @Override
  public LegalDocumentResponse latestDocument(LegalDocumentType type, String languageCode) {
    return toResponse(latest(type, languageCode), languageCode);
  }

  /** {@inheritDoc} */
  @Override
  public LegalDocumentResponse document(UUID documentId) {
    var document =
        legalDocuments
            .findById(documentId)
            .orElseThrow(() -> new HealthRamException(ErrorCode.RESOURCE_NOT_FOUND));
    return toResponse(document, document.getLanguageCode());
  }

  /** {@inheritDoc} */
  @Override
  public LegalDocumentPdf pdf(UUID documentId) {
    var document = document(documentId);
    var fileName =
        "healthram-%s-%s-%s.pdf"
            .formatted(
                document.type().replace('_', '-'), document.version(), document.languageCode());
    return new LegalDocumentPdf(pdfRenderer.render(document), fileName, document.contentHash());
  }

  /** {@inheritDoc} */
  @Override
  public void checkSignUpChoices(ConsentChoicesRequest choices) {
    validate(choices);
  }

  /** Checks the choices and returns the wording shown for each purpose. */
  private Map<ConsentKind, UUID> validate(ConsentChoicesRequest choices) {
    if (!choices.termsAndPrivacyAccepted()) {
      throw new HealthRamException(ErrorCode.CONSENT_REQUIRED, "terms and privacy not accepted");
    }
    choices.choices().keySet().stream()
        .filter(kind -> !kind.isSignUpPurpose())
        .findAny()
        .ifPresent(
            kind -> {
              throw new HealthRamException(
                  ErrorCode.VALIDATION_FAILED, kind + " is not chosen on the consents step");
            });
    var types = signUpTypes();
    ConsentKind.signUpPurposes().stream()
        .filter(kind -> types.containsKey(kind.code()) && types.get(kind.code()).isRequired())
        .filter(kind -> !choices.granted(kind))
        .findFirst()
        .ifPresent(
            kind -> {
              throw new HealthRamException(ErrorCode.CONSENT_REQUIRED, kind + " is required");
            });
    requireLatest(choices.termsDocumentId(), LegalDocumentType.TERMS);
    requireLatest(choices.privacyDocumentId(), LegalDocumentType.PRIVACY);
    return requireLatestTexts(choices.optionTextIds(), types);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public RecordedConsents record(ConsentGrant grant) {
    var choices = grant.choices();
    var textIds = validate(choices);

    var decisions = new EnumMap<ConsentKind, Boolean>(ConsentKind.class);
    decisions.put(ConsentKind.TERMS, true);
    decisions.put(ConsentKind.PRIVACY, true);
    ConsentKind.signUpPurposes().forEach(kind -> decisions.put(kind, choices.granted(kind)));
    grant.relationshipConsents().forEach(kind -> decisions.put(kind, true));

    // One captured_at for the whole set: they were given together.
    var now = clock.instant();
    var ids = new EnumMap<ConsentKind, Long>(ConsentKind.class);
    decisions.forEach(
        (kind, granted) ->
            ids.put(
                kind, ledger.save(entry(grant, kind, granted, textIds.get(kind), now)).getId()));
    return new RecordedConsents(ids);
  }

  /** {@inheritDoc} */
  @Override
  public PatientConsentsResponse patientConsents(UUID patientId, String languageCode) {
    var current =
        currentConsents.findByPatientId(patientId).stream()
            .collect(
                Collectors.toUnmodifiableMap(CurrentConsent::getConsentType, Function.identity()));
    var purposes =
        options(languageCode).stream()
            .map(
                option -> {
                  var decision = current.get(option.kind().code());
                  return new PurposeConsentResponse(
                      option,
                      decision != null && decision.isGranted(),
                      decision == null ? null : decision.getCapturedAt());
                })
            .toList();
    return new PatientConsentsResponse(
        purposes,
        acceptedSummary(patientId, LegalDocumentType.TERMS),
        acceptedSummary(patientId, LegalDocumentType.PRIVACY));
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public void changePurpose(ConsentChange change) {
    var kind = change.kind();
    if (!kind.isSignUpPurpose()) {
      throw new HealthRamException(ErrorCode.VALIDATION_FAILED, kind + " is not changed here");
    }
    var type =
        consentTypes
            .findById(kind.code())
            .orElseThrow(
                () -> new HealthRamException(ErrorCode.VALIDATION_FAILED, kind + " not offered"));
    if (type.isRequired() && !change.granted()) {
      throw new HealthRamException(ErrorCode.REQUIRED_CONSENT_LOCKED, kind + " is required");
    }
    if (change.textId() != null) {
      // Giving needs the wording now in force; withdrawing may name any version of it.
      requireText(kind, change.textId(), change.granted());
    } else if (change.granted()) {
      throw new HealthRamException(ErrorCode.VALIDATION_FAILED, "textId is required to give");
    }
    var unchanged =
        currentConsents
            .findByPatientIdAndConsentType(change.patientId(), kind.code())
            .map(current -> current.isGranted() == change.granted())
            .orElse(false);
    if (unchanged) {
      return;
    }
    var evidence = change.evidence();
    ledger.save(
        ConsentLedgerEntry.builder()
            .patientId(change.patientId())
            .consentType(kind.code())
            .granted(change.granted())
            .termsDocId(acceptedDocument(change.patientId(), LegalDocumentType.TERMS).orElse(null))
            .privacyDocId(
                acceptedDocument(change.patientId(), LegalDocumentType.PRIVACY).orElse(null))
            .consentTextId(change.textId())
            .givenByAccount(change.accountId())
            .captureMethod(evidence.method().dbValue())
            .evidenceRef(evidence.reference())
            .otpChallengeId(evidence.otpChallengeId())
            .clientIp(evidence.clientIp())
            .capturedAt(clock.instant())
            .build());
  }

  /** {@inheritDoc} */
  @Override
  public boolean isGranted(UUID patientId, ConsentKind kind) {
    return currentConsents
        .findByPatientIdAndConsentType(patientId, kind.code())
        .map(CurrentConsent::isGranted)
        .orElse(false);
  }

  private static ConsentLedgerEntry entry(
      ConsentGrant grant, ConsentKind kind, boolean granted, UUID textId, Instant now) {
    var choices = grant.choices();
    var evidence = grant.evidence();
    var builder =
        ConsentLedgerEntry.builder()
            .patientId(grant.patientId())
            .consentType(kind.code())
            .granted(granted)
            // The legal row records its own version; every other decision records the versions
            // in force when it was made.
            .termsDocId(kind == ConsentKind.PRIVACY ? null : choices.termsDocumentId())
            .privacyDocId(kind == ConsentKind.TERMS ? null : choices.privacyDocumentId())
            .consentTextId(textId)
            .captureMethod(evidence.method().dbValue())
            .evidenceRef(evidence.reference())
            .otpChallengeId(evidence.otpChallengeId())
            .clientIp(evidence.clientIp())
            .capturedAt(now);
    switch (grant.grantor()) {
      case ConsentGrant.Grantor.Account account -> builder.givenByAccount(account.accountId());
      case ConsentGrant.Grantor.Guardian guardian ->
          builder.givenByGuardianId(guardian.guardianId());
    }
    return builder.build();
  }

  private LegalDocumentResponse toResponse(LegalDocument document, String requestedLanguage) {
    return new LegalDocumentResponse(
        document.getId(),
        document.getDocType(),
        document.getVersion(),
        document.getLanguageCode(),
        requestedLanguage,
        document.getTitle(),
        document.getSubtitle(),
        document.getPublishedAt(),
        sections(document),
        document.getContentHash(),
        legalDocumentProperties.pdfUrl(document.getId()));
  }

  private static LegalDocumentSummary summary(LegalDocument document) {
    return new LegalDocumentSummary(
        document.getId(),
        document.getDocType(),
        document.getVersion(),
        document.getLanguageCode(),
        document.getTitle(),
        document.getPublishedAt());
  }

  /** A stored text that does not parse is a publishing fault, not the caller's. */
  private List<LegalSection> sections(LegalDocument document) {
    try {
      return objectMapper.readValue(document.getSections(), SECTIONS);
    } catch (JsonProcessingException e) {
      throw new IllegalStateException("legal document " + document.getId() + " is malformed", e);
    }
  }

  private Map<String, ConsentType> signUpTypes() {
    var codes = ConsentKind.signUpPurposes().stream().map(ConsentKind::code).toList();
    return consentTypes.findAllById(codes).stream()
        .collect(Collectors.toUnmodifiableMap(ConsentType::getCode, Function.identity()));
  }

  /**
   * The current version is the latest English one: every version is published in English first. It
   * is shown in the requested language when that translation exists, otherwise in English, never as
   * an older translation that is no longer in force.
   */
  private LegalDocument latest(LegalDocumentType type, String languageCode) {
    var docType = type.dbValue();
    var current =
        legalDocuments
            .findFirstByDocTypeAndLanguageCodeOrderByPublishedAtDescVersionDesc(
                docType, FALLBACK_LANGUAGE)
            .orElseThrow(() -> new IllegalStateException("no published " + docType + " document"));
    if (FALLBACK_LANGUAGE.equals(languageCode)) {
      return current;
    }
    return legalDocuments
        .findByDocTypeAndVersionAndLanguageCode(docType, current.getVersion(), languageCode)
        .orElse(current);
  }

  /**
   * The document must be the current version, in English or in a translation of that version: a
   * patient may read the Hindi text and accept it, but not an older version or an outdated
   * translation.
   */
  private void requireLatest(UUID documentId, LegalDocumentType type) {
    var document =
        legalDocuments
            .findById(documentId)
            .orElseThrow(
                () ->
                    new HealthRamException(
                        ErrorCode.LEGAL_DOCUMENT_OUTDATED, "unknown document " + documentId));
    if (!type.dbValue().equals(document.getDocType())) {
      throw new HealthRamException(
          ErrorCode.VALIDATION_FAILED, documentId + " is not a " + type.dbValue() + " document");
    }
    var current = latest(type, document.getLanguageCode());
    if (!current.getId().equals(document.getId())) {
      throw new HealthRamException(
          ErrorCode.LEGAL_DOCUMENT_OUTDATED,
          documentId + " replaced by " + current.getId() + " (" + current.getVersion() + ")");
    }
  }

  /**
   * The purposes of the consents step in display order, each with its latest wording in the
   * language. Every offered purpose must have a published wording.
   */
  private List<ConsentOptionResponse> options(String languageCode) {
    var types = signUpTypes();
    if (types.isEmpty()) {
      return List.of();
    }
    var texts = latestTexts(types.keySet(), languageCode);
    return ConsentKind.signUpPurposes().stream()
        .filter(kind -> types.containsKey(kind.code()))
        .map(
            kind -> {
              var type = types.get(kind.code());
              var text = texts.get(kind.code());
              if (text == null) {
                throw new IllegalStateException("no published text for " + kind.code());
              }
              return new ConsentOptionResponse(
                  kind,
                  text.getTitle(),
                  text.getExplanation(),
                  text.getId(),
                  text.getLanguageCode(),
                  type.isRequired(),
                  type.getChannelScope());
            })
        .toList();
  }

  /** The current wording of each purpose, in the language when translated, else in English. */
  private Map<String, ConsentTypeText> latestTexts(Collection<String> types, String languageCode) {
    return consentTexts.findLatest(types, languageCode, FALLBACK_LANGUAGE).stream()
        .collect(
            Collectors.toUnmodifiableMap(ConsentTypeText::getConsentType, Function.identity()));
  }

  /**
   * The wording shown must cover every offered purpose once, each the current version, in English
   * or in its translation, as with the legal documents. An unknown id is treated as outdated: the
   * app shows the step again.
   */
  private Map<ConsentKind, UUID> requireLatestTexts(
      Set<UUID> textIds, Map<String, ConsentType> offered) {
    var shown = consentTexts.findAllById(textIds);
    if (shown.size() != textIds.size()) {
      throw new HealthRamException(ErrorCode.CONSENT_TEXT_OUTDATED, "unknown consent text");
    }
    var byKind = new EnumMap<ConsentKind, ConsentTypeText>(ConsentKind.class);
    for (var text : shown) {
      var kind =
          purposeOf(text.getConsentType())
              .orElseThrow(
                  () ->
                      new HealthRamException(
                          ErrorCode.VALIDATION_FAILED, text.getId() + " is not a purpose text"));
      if (byKind.put(kind, text) != null) {
        throw new HealthRamException(ErrorCode.VALIDATION_FAILED, "two texts for " + kind);
      }
    }
    ConsentKind.signUpPurposes().stream()
        .filter(kind -> offered.containsKey(kind.code()) && !byKind.containsKey(kind))
        .findFirst()
        .ifPresent(
            kind -> {
              throw new HealthRamException(
                  ErrorCode.VALIDATION_FAILED, "the wording of " + kind + " was not sent");
            });
    byKind.values().stream()
        .collect(Collectors.groupingBy(ConsentTypeText::getLanguageCode))
        .forEach(
            (language, texts) -> {
              var latest =
                  latestTexts(
                      texts.stream().map(ConsentTypeText::getConsentType).toList(), language);
              texts.stream()
                  .filter(t -> !t.getId().equals(latest.get(t.getConsentType()).getId()))
                  .findFirst()
                  .ifPresent(
                      t -> {
                        throw new HealthRamException(
                            ErrorCode.CONSENT_TEXT_OUTDATED, t.getConsentType() + " text replaced");
                      });
            });
    var ids = new EnumMap<ConsentKind, UUID>(ConsentKind.class);
    byKind.forEach((kind, text) -> ids.put(kind, text.getId()));
    return ids;
  }

  /** The wording must be of this purpose and, when {@code latest}, the current version. */
  private void requireText(ConsentKind kind, UUID textId, boolean latest) {
    var text =
        consentTexts
            .findById(textId)
            .orElseThrow(
                () -> new HealthRamException(ErrorCode.CONSENT_TEXT_OUTDATED, "unknown text"));
    if (!kind.code().equals(text.getConsentType())) {
      throw new HealthRamException(ErrorCode.VALIDATION_FAILED, textId + " is not of " + kind);
    }
    if (latest) {
      var current = latestTexts(List.of(kind.code()), text.getLanguageCode()).get(kind.code());
      if (!text.getId().equals(current.getId())) {
        throw new HealthRamException(ErrorCode.CONSENT_TEXT_OUTDATED, kind + " text replaced");
      }
    }
  }

  /** The legal version a patient last accepted, from the ledger row that recorded it. */
  private Optional<UUID> acceptedDocument(UUID patientId, LegalDocumentType type) {
    var kind = type == LegalDocumentType.TERMS ? ConsentKind.TERMS : ConsentKind.PRIVACY;
    return ledger
        .findFirstByPatientIdAndConsentTypeOrderByCapturedAtDescIdDesc(patientId, kind.code())
        .filter(ConsentLedgerEntry::isGranted)
        .map(
            entry ->
                type == LegalDocumentType.TERMS ? entry.getTermsDocId() : entry.getPrivacyDocId());
  }

  private LegalDocumentSummary acceptedSummary(UUID patientId, LegalDocumentType type) {
    return acceptedDocument(patientId, type)
        .flatMap(legalDocuments::findById)
        .map(ConsentServiceImpl::summary)
        .orElse(null);
  }

  private static Optional<ConsentKind> purposeOf(String code) {
    return ConsentKind.signUpPurposes().stream().filter(k -> k.code().equals(code)).findFirst();
  }
}
