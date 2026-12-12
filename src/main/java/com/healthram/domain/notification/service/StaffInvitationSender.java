/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.notification.service;

import java.net.URI;
import java.time.Instant;

import com.healthram.common.exception.HealthRamException;

/**
 * Sends staff invitation e-mails: the one-time link a new staff member, or one whose access was
 * reset, uses to set their own password and authenticator.
 *
 * <p>Production needs an implementation backed by a transactional e-mail provider (for example
 * Amazon SES). Until one exists, the application refuses to start outside the {@code local} and
 * {@code test} profiles, which use {@link
 * com.healthram.domain.notification.service.impl.LoggingStaffInvitationSender}.
 */
public interface StaffInvitationSender {

  /**
   * Sends an invitation.
   *
   * @param invitation recipient and link
   * @throws HealthRamException with {@code SERVICE_UNAVAILABLE} if it cannot be sent
   */
  void send(StaffInvitation invitation);

  /**
   * An invitation e-mail.
   *
   * @param email the recipient
   * @param displayName the recipient's name, for the greeting
   * @param link the one-time link; a secret, never logged outside development
   * @param expiresAt when the link stops working
   * @param reset {@code true} if this replaces lost access rather than welcoming a new member
   */
  record StaffInvitation(
      String email, String displayName, URI link, Instant expiresAt, boolean reset) {

    /** Returns a description without the link, so it cannot leak into logs. */
    @Override
    public String toString() {
      return "StaffInvitation[expiresAt=" + expiresAt + ", reset=" + reset + "]";
    }
  }
}
