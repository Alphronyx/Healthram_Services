/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.support;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Base64;
import java.util.List;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import com.healthram.domain.auth.service.Totp;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;

/**
 * One embedded PostgreSQL 16 for the whole test run, loaded with the project's schema scripts.
 *
 * <p>The scripts in {@code src/test/resources/db/schema} (copies of the ones run on real databases,
 * sample data included) are loaded once into the database {@value #TEMPLATE}. Every test then gets
 * a fresh copy, {@value #DATABASE}, made with {@code CREATE DATABASE … TEMPLATE}, which takes a
 * fraction of a second.
 *
 * <p>The template also gets known staff credentials, which the sample data only has as
 * placeholders: password {@link #STAFF_PASSWORD} for every workforce account and authenticator
 * secret {@link #STAFF_TOTP_SECRET} for every active one, encrypted with the test profile's key.
 */
public final class TestDatabase {

  /** Password of every sample workforce account in tests. */
  public static final String STAFF_PASSWORD = "HealthRam-Test-2026!";

  /** Authenticator secret (Base32) of every active sample workforce account in tests. */
  public static final String STAFF_TOTP_SECRET = "JBSWY3DPEHPK3PXP";

  /** Must match {@code healthram.auth.totp.encryption-key} in {@code application-test.yml}. */
  private static final String TEST_TOTP_KEY = "dGVzdC1vbmx5LXRvdHAtZW5jcnlwdGlvbi1rZXkhISE=";

  private static final String TEMPLATE = "healthram_template";
  private static final String DATABASE = "healthram";

  private static final Path SCHEMA_DIR = Path.of("src", "test", "resources", "db", "schema");
  private static final List<String> SCRIPTS =
      List.of(
          "00_extensions_and_common.sql",
          "01_ref.sql",
          "02_identity.sql",
          "03_consent_documents.sql",
          "04_pharmacy.sql",
          "05_patient.sql",
          "06_views_and_functions.sql",
          "10_seed_reference.sql",
          "16_signup_consents.sql",
          "17_delivery_waitlist.sql",
          "11_standards.sql",
          "18_allergen_starter_list.sql",
          "19_health_profile.sql",
          "12_catalog.sql",
          "13_rx.sql",
          "14_seed_catalog_rx.sql",
          "23_legal_document_content.sql",
          "24_current_medicines.sql",
          "25_consent_texts.sql",
          "26_device_sign_in.sql",
          "27_language_display_order.sql",
          "28_support_contact.sql",
          "29_app_attest_key.sql",
          "33_legal_document_publishing.sql",
          "34_address_location.sql",
          "35_support_callback.sql",
          "36_account_settings.sql",
          "20_sample_data.sql",
          "21_sample_data_standards.sql",
          "22_sample_catalog_rx.sql");

  private static final EmbeddedPostgres POSTGRES = start();

  static {
    // Check every pooled connection before use: reset() drops the database under the pool.
    System.setProperty("com.zaxxer.hikari.aliveBypassWindowMs", "0");
  }

  private TestDatabase() {}

  /**
   * Returns the JDBC URL of the per-test database.
   *
   * @return the URL
   */
  public static String url() {
    return POSTGRES.getJdbcUrl("postgres", DATABASE);
  }

  /**
   * Replaces the per-test database with a fresh copy of the template. Call after evicting pooled
   * connections.
   */
  public static void reset() {
    try (var admin = POSTGRES.getPostgresDatabase().getConnection();
        var sql = admin.createStatement()) {
      sql.execute("DROP DATABASE IF EXISTS " + DATABASE + " WITH (FORCE)");
      sql.execute("CREATE DATABASE " + DATABASE + " TEMPLATE " + TEMPLATE);
    } catch (SQLException e) {
      throw new IllegalStateException("Cannot reset the test database", e);
    }
  }

  private static EmbeddedPostgres start() {
    try {
      var postgres = EmbeddedPostgres.builder().setLocaleConfig("encoding", "UTF8").start();
      Runtime.getRuntime().addShutdownHook(new Thread(() -> closeQuietly(postgres)));
      try (var admin = postgres.getPostgresDatabase().getConnection();
          var sql = admin.createStatement()) {
        sql.execute("CREATE DATABASE " + TEMPLATE);
      }
      try (var db = postgres.getDatabase("postgres", TEMPLATE).getConnection()) {
        for (var script : SCRIPTS) {
          run(db, script);
        }
        setStaffCredentials(db);
      }
      try (var admin = postgres.getPostgresDatabase().getConnection();
          var sql = admin.createStatement()) {
        sql.execute("CREATE DATABASE " + DATABASE + " TEMPLATE " + TEMPLATE);
      }
      return postgres;
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot start embedded PostgreSQL", e);
    } catch (SQLException e) {
      throw new IllegalStateException("Cannot load the schema scripts: " + e.getMessage(), e);
    }
  }

  private static void run(Connection db, String script) throws IOException, SQLException {
    var text = Files.readString(SCHEMA_DIR.resolve(script), StandardCharsets.UTF_8);
    try (var sql = db.createStatement()) {
      sql.execute(text);
    } catch (SQLException e) {
      throw new SQLException(script + ": " + e.getMessage(), e.getSQLState(), e);
    }
  }

  private static void setStaffCredentials(Connection db) throws SQLException {
    try (var update =
        db.prepareStatement(
            """
            UPDATE identity.credential c
               SET secret_hash = '{bcrypt}' || crypt(?, gen_salt('bf', 4))
              FROM identity.user_account u
             WHERE c.user_id = u.id AND u.realm = 'workforce' AND c.kind = 'password'
            """)) {
      update.setString(1, STAFF_PASSWORD);
      update.executeUpdate();
    }
    try (var update =
        db.prepareStatement(
            """
            UPDATE identity.credential c
               SET secret_encrypted = ?, last_used_at = NULL
              FROM identity.user_account u
             WHERE c.user_id = u.id AND u.realm = 'workforce' AND c.kind = 'totp'
            """)) {
      update.setBytes(1, encrypt(Totp.fromBase32(STAFF_TOTP_SECRET)));
      update.executeUpdate();
    }
  }

  /** Encrypts like {@code SecretCipher}: version 1, 12-byte nonce, AES-256-GCM. */
  private static byte[] encrypt(byte[] seed) {
    try {
      var nonce = new byte[12];
      var cipher = Cipher.getInstance("AES/GCM/NoPadding");
      cipher.init(
          Cipher.ENCRYPT_MODE,
          new SecretKeySpec(Base64.getDecoder().decode(TEST_TOTP_KEY), "AES"),
          new GCMParameterSpec(128, nonce));
      var ciphertext = cipher.doFinal(seed);
      var stored = new byte[1 + nonce.length + ciphertext.length];
      stored[0] = 1;
      System.arraycopy(nonce, 0, stored, 1, nonce.length);
      System.arraycopy(ciphertext, 0, stored, 1 + nonce.length, ciphertext.length);
      return stored;
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException(e);
    }
  }

  private static void closeQuietly(EmbeddedPostgres postgres) {
    try {
      postgres.close();
    } catch (IOException e) {
      // shutting down anyway
    }
  }
}
