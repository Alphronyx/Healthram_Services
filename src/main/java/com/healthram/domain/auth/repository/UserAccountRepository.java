/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.healthram.common.security.Realm;
import com.healthram.domain.auth.entity.UserAccount;

/** Reads and writes {@code identity.user_account}. */
public interface UserAccountRepository
    extends JpaRepository<UserAccount, UUID>, JpaSpecificationExecutor<UserAccount> {

  /**
   * Reports whether a live account of the realm already uses an e-mail address or mobile number;
   * the database allows each only once per realm.
   *
   * @param realm the realm
   * @param email the e-mail address, compared without regard to case
   * @param mobileE164 the mobile number, or {@code null}
   * @return {@code true} if either is taken
   */
  @Query(
      """
      select count(a) > 0 from UserAccount a
       where a.realm = :realm and a.deletedAt is null
         and (a.email = :email or a.mobileE164 = :mobile)
      """)
  boolean existsByEmailOrMobile(
      @Param("realm") Realm realm,
      @Param("email") String email,
      @Param("mobile") String mobileE164);

  /**
   * Finds a live account of a realm by mobile number.
   *
   * @param realm the realm
   * @param mobileE164 the number in E.164 form
   * @return the account, if any
   */
  Optional<UserAccount> findByRealmAndMobileE164AndDeletedAtIsNull(Realm realm, String mobileE164);

  /**
   * Finds a live staff account by e-mail address. The column is {@code citext}, so the comparison
   * ignores case.
   *
   * @param realm {@link Realm#WORKFORCE}
   * @param email the address
   * @return the account, if any
   */
  @Query(
      "select a from UserAccount a"
          + " where a.realm = :realm and a.email = :email and a.deletedAt is null")
  Optional<UserAccount> findByEmail(@Param("realm") Realm realm, @Param("email") String email);

  /**
   * Reports whether a language code exists and is active in {@code ref.language}.
   *
   * @param code the code, for example {@code or}
   * @return {@code true} if it can be used as an account's language
   */
  @Query(
      value = "SELECT EXISTS (SELECT 1 FROM ref.language WHERE code = :code AND is_active)",
      nativeQuery = true)
  boolean isActiveLanguage(@Param("code") String code);
}
