/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.support;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.web.util.UriComponentsBuilder;

import com.healthram.domain.notification.service.StaffInvitationSender;

/** Test {@link StaffInvitationSender} that records every invitation instead of e-mailing it. */
public class RecordingStaffInvitationSender implements StaffInvitationSender {

  private final List<StaffInvitation> sent = new CopyOnWriteArrayList<>();

  /** {@inheritDoc} */
  @Override
  public void send(StaffInvitation invitation) {
    sent.add(invitation);
  }

  /**
   * Returns the last invitation sent to an address.
   *
   * @param email the address
   * @return the invitation
   * @throws AssertionError if none was sent
   */
  public StaffInvitation last(String email) {
    return sent.reversed().stream()
        .filter(invitation -> invitation.email().equalsIgnoreCase(email))
        .findFirst()
        .orElseThrow(() -> new AssertionError("No invitation was sent to " + email));
  }

  /**
   * Returns the token in the last invitation link sent to an address.
   *
   * @param email the address
   * @return the token
   */
  public String lastToken(String email) {
    return UriComponentsBuilder.fromUri(last(email).link())
        .build()
        .getQueryParams()
        .getFirst("token");
  }

  /**
   * Returns how many invitations were sent to an address.
   *
   * @param email the address
   * @return the count
   */
  public long sentCount(String email) {
    return sent.stream().filter(invitation -> invitation.email().equalsIgnoreCase(email)).count();
  }

  /** Forgets every recorded invitation. */
  public void reset() {
    sent.clear();
  }
}
