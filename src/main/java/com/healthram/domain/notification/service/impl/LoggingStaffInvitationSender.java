/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.notification.service.impl;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import com.healthram.domain.notification.service.StaffInvitationSender;

import lombok.extern.slf4j.Slf4j;

/**
 * Development-only {@link StaffInvitationSender} that writes the invitation link to the application
 * log instead of sending an e-mail.
 *
 * <p>Active only in the {@code local} and {@code test} profiles: the link lets whoever holds it set
 * the account's password.
 */
@Slf4j
@Service
@Profile({"local", "test"})
public class LoggingStaffInvitationSender implements StaffInvitationSender {

  /** {@inheritDoc} Logs the link at WARN level so it stands out in the local console. */
  @Override
  public void send(StaffInvitation invitation) {
    log.warn(
        "[LOCAL ONLY – E-MAIL NOT SENT] {} for {}: {} (valid until {})",
        invitation.reset() ? "Access reset" : "Invitation",
        invitation.displayName(),
        invitation.link(),
        invitation.expiresAt());
  }
}
