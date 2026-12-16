/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.request;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

import com.healthram.domain.consent.enums.ConsentChannel;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A switch on Account &gt; Privacy and my data, turned on or off.
 *
 * @param granted {@code true} to give the consent, {@code false} to withdraw it
 * @param textId the {@code option.textId} shown with the switch; required to give
 * @param channel where it was changed; {@code APP} when not sent
 */
@Schema(description = "Turn one consent on or off")
public record ConsentChangeRequest(
    @Schema(example = "false") @NotNull Boolean granted,
    @Schema(example = "d1000000-0000-4000-8000-000000000006") UUID textId,
    @Schema(example = "APP") ConsentChannel channel) {

  /**
   * Returns where it was changed; the app when not sent.
   *
   * @return the channel
   */
  public ConsentChannel channelOrApp() {
    return channel == null ? ConsentChannel.APP : channel;
  }
}
