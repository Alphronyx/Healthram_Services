/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.support;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Request bodies for patient sign-up (screens 1.7, 1.8, 1.12), as mutable maps tests can adjust.
 */
public final class SignUpRequests {

  /** The English Terms of Use in the reference data. */
  public static final String TERMS_EN = "d0000000-0000-4000-8000-000000000001";

  /** The English Privacy Policy in the reference data. */
  public static final String PRIVACY_EN = "d0000000-0000-4000-8000-000000000004";

  /** The English wording of the six purposes on 1.12, version 1.0. */
  public static final List<String> OPTION_TEXTS_EN =
      List.of(
          "d1000000-0000-4000-8000-000000000001",
          "d1000000-0000-4000-8000-000000000002",
          "d1000000-0000-4000-8000-000000000003",
          "d1000000-0000-4000-8000-000000000004",
          "d1000000-0000-4000-8000-000000000005",
          "d1000000-0000-4000-8000-000000000006");

  private SignUpRequests() {}

  /**
   * Returns a date of birth well over 18.
   *
   * @return 14 March 1958
   */
  public static LocalDate adultDob() {
    return LocalDate.of(1958, 3, 14);
  }

  /**
   * Returns a complete "Myself" sign-up.
   *
   * @param dob the date of birth
   * @param pincode the PIN code
   * @param state the state, or {@code null} to leave it out
   * @return the body
   */
  public static Map<String, Object> selfRequest(LocalDate dob, String pincode, String state) {
    var request = new HashMap<String, Object>();
    request.put("person", person(dob));
    request.put("address", address(pincode, state));
    request.put("consents", consentChoices());
    request.put("channel", "APP");
    return request;
  }

  /**
   * Returns the "about you" step.
   *
   * @param dob the date of birth
   * @return the person
   */
  public static Map<String, Object> person(LocalDate dob) {
    return Map.of("fullName", "Kamala Iyer", "dateOfBirth", dob.toString(), "gender", "FEMALE");
  }

  /**
   * Returns the address step.
   *
   * @param pincode the PIN code
   * @param state the state, or {@code null} to leave it out
   * @return the address
   */
  public static Map<String, Object> address(String pincode, String state) {
    var address = new HashMap<String, Object>();
    address.put("label", "HOME");
    address.put("line1", "14, 3rd Cross");
    address.put("area", "Unit 4");
    address.put("pincode", pincode);
    address.put("city", "Bhubaneswar");
    if (state != null) {
      address.put("state", state);
    }
    return address;
  }

  /**
   * Returns the consents step with every required purpose ticked.
   *
   * @return the choices
   */
  public static Map<String, Object> consentChoices() {
    var choices = new HashMap<String, Object>();
    choices.put("termsDocumentId", TERMS_EN);
    choices.put("privacyDocumentId", PRIVACY_EN);
    choices.put("termsAndPrivacyAccepted", true);
    choices.put(
        "choices",
        Map.of(
            "HEALTH_DATA_PROCESSING", true,
            "PHARMACY_SHARING", true,
            "PAYMENT_PARTNER_SHARING", true,
            "WHATSAPP_ORDER_UPDATES", true,
            "MARKETING", false));
    choices.put("optionTextIds", OPTION_TEXTS_EN);
    return choices;
  }

  /**
   * Returns the consents part of a request, to change it.
   *
   * @param request a sign-up request
   * @return its consents
   */
  @SuppressWarnings("unchecked")
  public static Map<String, Object> consents(Map<String, Object> request) {
    return (Map<String, Object>) request.get("consents");
  }

  /**
   * Returns the address part of a request, to change it.
   *
   * @param request a sign-up request
   * @return its address
   */
  @SuppressWarnings("unchecked")
  public static Map<String, Object> addressOf(Map<String, Object> request) {
    return (Map<String, Object>) request.get("address");
  }
}
