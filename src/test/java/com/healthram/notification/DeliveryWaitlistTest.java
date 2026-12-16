/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.notification;

import static com.healthram.support.SignUpRequests.addressOf;
import static com.healthram.support.SignUpRequests.adultDob;
import static com.healthram.support.SignUpRequests.selfRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.healthram.common.util.IndianTime;
import com.healthram.domain.notification.service.DeliveryNoticeService;
import com.healthram.support.RecordingSmsService.DeliveryNotice;
import com.healthram.support.SecurityIntegrationTest;

/**
 * Screen 1.9 end to end: "Notify me by SMS when delivery starts here" is saved at sign-up, an admin
 * opens the PIN code, and the job sends one SMS in the account's language, in the daytime, with
 * retries.
 */
class DeliveryWaitlistTest extends SecurityIntegrationTest {

  private static final String SELF = "/v1/enrollment/self";
  private static final String AREAS = "/v1/admin/service-areas/";

  /** A number with no account in the sample data. */
  private static final String MOBILE = "9876543210";

  private static final String MOBILE_E164 = "+91" + MOBILE;

  /** This test's rows; the sample data has a waitlist row of its own. */
  private static final String MINE = " WHERE mobile_e164 LIKE '+9198765%'";

  /** Another number with no account. */
  private static final String OTHER_MOBILE = "9876543211";

  /** Known to us, not served. */
  private static final String BERHAMPUR = "760001";

  /** Not in our list at all. */
  private static final String UNKNOWN = "751003";

  private static final String OPS = "deepak.rath@healthram.in";
  private static final String FINANCE = "meera.patnaik@healthram.in";

  @Autowired private DeliveryNoticeService deliveryNotices;

  @BeforeEach
  void daytimeInIndia() {
    clock.set(atIndianTime(0, LocalTime.of(10, 0)));
  }

  @Test
  @DisplayName("the tick is saved with the account's mobile and language; nothing is sent yet")
  void tickIsSaved() throws Exception {
    signUp("or", BERHAMPUR, null, true);

    assertThat(
            jdbc.sql(
                    """
                    SELECT pincode || '|' || mobile_e164 || '|' || language_code || '|' || attempts
                      FROM patient.delivery_waitlist WHERE mobile_e164 = '+919876543210'
                    """)
                .query(String.class)
                .single())
        .isEqualTo(BERHAMPUR + "|" + MOBILE_E164 + "|or|0");
    assertThat(deliveryNotices.sendDue()).isZero();
    assertThat(sms.deliveryNotices()).isEmpty();
  }

  @Test
  @DisplayName("no tick, or a PIN code we already serve, adds nothing to the waitlist")
  void nothingToWaitFor() throws Exception {
    signUp(MOBILE, "en", BERHAMPUR, null, false);
    assertThat(waitlistCount()).isZero();

    signUp(OTHER_MOBILE, "en", "751001", null, true);
    assertThat(waitlistCount()).isZero();
  }

  @Test
  @DisplayName("opening the PIN code sends one SMS in the account's language, and only once")
  void openingSendsOnce() throws Exception {
    signUp("or", BERHAMPUR, null, true);

    open(BERHAMPUR).andExpect(status().isOk()).andExpect(jsonPath("$.serviceable").value(true));

    assertThat(deliveryNotices.sendDue()).isEqualTo(1);
    assertThat(sms.deliveryNotices())
        .containsExactly(new DeliveryNotice(MOBILE_E164, "or", BERHAMPUR));
    assertThat(
            jdbc.sql("SELECT notified_at IS NOT NULL FROM patient.delivery_waitlist" + MINE)
                .query(Boolean.class)
                .single())
        .isTrue();

    clock.advance(Duration.ofHours(1));
    assertThat(deliveryNotices.sendDue()).isZero();
    assertThat(sms.deliveryNotices()).hasSize(1);
  }

  @Test
  @DisplayName("a PIN code not in our list is added when it is opened, and its patients are told")
  void unknownPincode() throws Exception {
    signUp("en", UNKNOWN, "Odisha", true);

    open(UNKNOWN).andExpect(jsonPath("$.known").value(true));

    assertThat(deliveryNotices.sendDue()).isEqualTo(1);
    assertThat(sms.deliveryNotices().getFirst().languageCode()).isEqualTo("en");
  }

  @Test
  @DisplayName("no messages at night: they wait for the morning")
  void quietHours() throws Exception {
    signUp("en", BERHAMPUR, null, true);
    open(BERHAMPUR);

    clock.set(atIndianTime(0, LocalTime.of(22, 30)));
    assertThat(deliveryNotices.sendDue()).isZero();
    clock.set(atIndianTime(1, LocalTime.of(8, 59)));
    assertThat(deliveryNotices.sendDue()).isZero();

    clock.set(atIndianTime(1, LocalTime.of(9, 0)));
    assertThat(deliveryNotices.sendDue()).isEqualTo(1);
  }

  @Test
  @DisplayName("a gateway failure is retried after a backoff, and given up after five attempts")
  void retries() throws Exception {
    signUp("en", BERHAMPUR, null, true);
    open(BERHAMPUR);
    sms.setFailing(true);

    assertThat(deliveryNotices.sendDue()).isZero();
    assertThat(
            jdbc.sql(
                    "SELECT attempts || '|' || (last_error IS NOT NULL) FROM patient.delivery_waitlist"
                        + MINE)
                .query(String.class)
                .single())
        .isEqualTo("1|true");

    // Not again before the 5-minute backoff.
    clock.advance(Duration.ofMinutes(4));
    deliveryNotices.sendDue();
    assertThat(attempts()).isEqualTo(1);

    // 5, 10, 20, 40 minutes: four more failures, then it is given up.
    for (var wait : new int[] {1, 10, 20, 40}) {
      clock.advance(Duration.ofMinutes(wait));
      deliveryNotices.sendDue();
    }
    assertThat(attempts()).isEqualTo(5);

    sms.setFailing(false);
    clock.advance(Duration.ofHours(6));
    assertThat(deliveryNotices.sendDue()).isZero();
  }

  @Test
  @DisplayName("a failure then a success: the SMS is sent on the retry")
  void recoversAfterFailure() throws Exception {
    signUp("en", BERHAMPUR, null, true);
    open(BERHAMPUR);
    sms.setFailing(true);
    deliveryNotices.sendDue();

    sms.setFailing(false);
    clock.advance(Duration.ofMinutes(5));
    assertThat(deliveryNotices.sendDue()).isEqualTo(1);
    assertThat(attempts()).isEqualTo(2);
  }

  @Test
  @DisplayName("a lease that ran out (the instance died mid-send) is claimed again")
  void expiredLease() throws Exception {
    signUp("en", BERHAMPUR, null, true);
    open(BERHAMPUR);
    jdbc.sql(
            "UPDATE patient.delivery_waitlist SET attempts = 1, claimed_until = ?::timestamptz"
                + MINE)
        .param(clock.instant().plus(Duration.ofMinutes(5)).toString())
        .update();

    assertThat(deliveryNotices.sendDue()).as("still leased").isZero();
    clock.advance(Duration.ofMinutes(6));
    assertThat(deliveryNotices.sendDue()).isEqualTo(1);
  }

  @Test
  @DisplayName("a patient who has moved to another PIN code is not told about the old one")
  void movedAway() throws Exception {
    signUp("en", BERHAMPUR, null, true);
    jdbc.sql(
            "UPDATE patient.address SET pincode = '751001' WHERE recipient_mobile = '"
                + MOBILE_E164
                + "'")
        .update();

    open(BERHAMPUR);

    assertThat(deliveryNotices.sendDue()).isZero();
  }

  @Test
  @DisplayName("only operations and admin staff may open PIN codes; the request is checked")
  void openingIsRestricted() throws Exception {
    put(AREAS + BERHAMPUR, staffToken(FINANCE), area(true, false))
        .andExpect(status().isForbidden());
    var patient = signInConsumer(MOBILE).get("accessToken").asText();
    put(AREAS + BERHAMPUR, patient, area(true, false)).andExpect(status().isForbidden());

    var ops = staffToken(OPS);
    put(AREAS + BERHAMPUR, ops, area(false, true))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("HRGEN001"));
    put(AREAS + "012345", ops, area(true, false)).andExpect(status().isBadRequest());

    put(AREAS + BERHAMPUR, ops, area(false, false))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.serviceable").value(false));
  }

  // ── Helpers ─────────────────────────────────────────────────────────────

  /** A time of day in India, today or a number of days later. */
  private static Instant atIndianTime(int daysFromToday, LocalTime time) {
    return LocalDate.now(IndianTime.ZONE)
        .plusDays(daysFromToday)
        .atTime(time)
        .atZone(IndianTime.ZONE)
        .toInstant();
  }

  /** Signs a new account in, in a language, and creates its own profile at a PIN code. */
  private void signUp(String language, String pincode, String state, boolean notify)
      throws Exception {
    signUp(MOBILE, language, pincode, state, notify);
  }

  private void signUp(String mobile, String language, String pincode, String state, boolean notify)
      throws Exception {
    var otp = requestOtp(mobile);
    var verify = new HashMap<String, Object>();
    verify.put("mobileNumber", mobile);
    verify.put("otp", otp);
    verify.put("language", language);
    verify.put("device", device("install-" + mobile));
    var token = body(post("/v1/auth/otp/verify", verify)).get("accessToken").asText();
    var request = selfRequest(adultDob(), pincode, state);
    addressOf(request).put("notifyWhenServed", notify);
    post(SELF, token, request).andExpect(status().isCreated());
  }

  private ResultActions open(String pincode) throws Exception {
    return put(AREAS + pincode, staffToken(OPS), area(true, false));
  }

  private static Map<String, Object> area(boolean serviceable, boolean express) {
    return Map.of(
        "city",
        "Berhampur",
        "state",
        "Odisha",
        "serviceable",
        serviceable,
        "expressAvailable",
        express,
        "coldChainAvailable",
        false);
  }

  private ResultActions put(String path, String token, Object body) throws Exception {
    return perform(
        MockMvcRequestBuilders.put(path)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
            .contentType("application/json")
            .content(objectMapper.writeValueAsString(body)));
  }

  private long waitlistCount() {
    return jdbc.sql("SELECT count(*) FROM patient.delivery_waitlist" + MINE)
        .query(Long.class)
        .single();
  }

  private int attempts() {
    return jdbc.sql("SELECT attempts FROM patient.delivery_waitlist" + MINE)
        .query(Integer.class)
        .single();
  }
}
