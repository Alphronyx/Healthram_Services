/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Generated;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.generator.EventType;

import com.healthram.common.security.Realm;
import com.healthram.domain.auth.enums.AccountStatus;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * {@code identity.user_account}: who signs in.
 *
 * <p>Consumers (patients, caregivers) sign in by mobile number and OTP; staff (workforce) by
 * e-mail, password and authenticator app. The same person may have one account in each realm. What
 * an account may do comes from its roles ({@link UserRole}); whose data it may see comes from role
 * scope and, for consumers, from {@code patient.account_link}.
 *
 * <p>{@code created_at} and {@code updated_at} are maintained by the database.
 */
@Entity
@Table(schema = "identity", name = "user_account")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserAccount {

  @Id @UuidGenerator private UUID id;

  @Column(nullable = false, updatable = false)
  private Realm realm;

  /** E.164 mobile number; required for consumers. */
  @Column(name = "mobile_e164")
  private String mobileE164;

  /** E-mail address ({@code citext}); required for staff. */
  private String email;

  @Column(nullable = false)
  private String displayName;

  @Column(nullable = false)
  private String languageCode;

  @Column(nullable = false)
  private AccountStatus status;

  private Instant lastLoginAt;

  @Generated(event = EventType.INSERT)
  @Column(insertable = false, updatable = false)
  private Instant createdAt;

  @Generated(event = {EventType.INSERT, EventType.UPDATE})
  @Column(insertable = false, updatable = false)
  private Instant updatedAt;

  private Instant deletedAt;

  /**
   * Creates an active consumer account, at first OTP sign-in.
   *
   * @param mobileE164 the verified mobile number
   * @param displayName the name shown until the user completes their profile
   * @param languageCode the preferred language ({@code en}, {@code hi}, {@code or})
   * @return the new account
   */
  public static UserAccount newConsumer(
      String mobileE164, String displayName, String languageCode) {
    var account = new UserAccount();
    account.realm = Realm.CONSUMER;
    account.mobileE164 = mobileE164;
    account.displayName = displayName;
    account.languageCode = languageCode;
    account.status = AccountStatus.ACTIVE;
    return account;
  }

  /**
   * Creates a staff account. It starts {@code pending}: the database refuses an active staff
   * account without an authenticator, so it becomes active when its owner sets one up.
   *
   * @param email the sign-in e-mail address
   * @param mobileE164 the mobile number in E.164 form, or {@code null}
   * @param displayName the name shown in the portals
   * @param languageCode the preferred language
   * @return the new, unsaved account
   */
  public static UserAccount newWorkforce(
      String email, String mobileE164, String displayName, String languageCode) {
    var account = new UserAccount();
    account.realm = Realm.WORKFORCE;
    account.email = email;
    account.mobileE164 = mobileE164;
    account.displayName = displayName;
    account.languageCode = languageCode;
    account.status = AccountStatus.PENDING;
    return account;
  }

  /**
   * Reports whether this is a staff account that has not been deleted.
   *
   * @return {@code true} for live workforce accounts
   */
  public boolean isLiveWorkforce() {
    return realm == Realm.WORKFORCE && deletedAt == null;
  }

  /**
   * Disables the account; it can no longer sign in.
   *
   * @throws IllegalStateException if it is already disabled
   */
  public void disable() {
    if (status == AccountStatus.DISABLED) {
      throw new IllegalStateException("already disabled");
    }
    this.status = AccountStatus.DISABLED;
  }

  /**
   * Re-enables a disabled account: active again if it still has an authenticator, otherwise pending
   * until one is set up.
   *
   * @param hasAuthenticator whether a live TOTP credential exists
   * @throws IllegalStateException if the account is not disabled
   */
  public void enable(boolean hasAuthenticator) {
    if (status != AccountStatus.DISABLED) {
      throw new IllegalStateException("not disabled");
    }
    this.status = hasAuthenticator ? AccountStatus.ACTIVE : AccountStatus.PENDING;
  }

  /**
   * Returns the account to {@code pending} after its password and authenticator were revoked; the
   * next sign-in sets up a new authenticator.
   *
   * @throws IllegalStateException if the account is disabled
   */
  public void resetToPending() {
    this.status =
        switch (status) {
          case DISABLED -> throw new IllegalStateException("disabled accounts are not reset");
          case PENDING, ACTIVE, LOCKED -> AccountStatus.PENDING;
        };
  }

  /**
   * Reports whether the account may complete a sign-in: active, or a staff account that has not set
   * up its authenticator yet.
   *
   * @return {@code true} if pending or active and not deleted
   */
  public boolean canSignIn() {
    return deletedAt == null && (status == AccountStatus.ACTIVE || status == AccountStatus.PENDING);
  }

  /**
   * Changes the language the app and every SMS use.
   *
   * @param languageCode an active language, already checked
   * @return {@code true} if it changed
   */
  public boolean changeLanguage(String languageCode) {
    if (languageCode.equals(this.languageCode)) {
      return false;
    }
    this.languageCode = languageCode;
    return true;
  }

  /** Activates a pending account, once its sign-in factors are complete. */
  public void activate() {
    this.status = AccountStatus.ACTIVE;
  }

  /**
   * Changes the name shown in the apps, for example to the patient's name once the profile is
   * created (it is the masked mobile number until then).
   *
   * @param displayName the new name
   */
  public void rename(String displayName) {
    this.displayName = displayName;
  }

  /**
   * Records a completed sign-in.
   *
   * @param now the sign-in time
   */
  public void recordSignIn(Instant now) {
    this.lastLoginAt = now;
  }
}
