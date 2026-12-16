/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.consent.dto.response;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * One section of a legal text: a heading and its blocks, drawn as one card section on screens 1.5
 * and 1.6.
 *
 * @param id a stable name for the section, for links into it ({@code what-we-collect})
 * @param heading the heading, in the document's language
 * @param blocks the paragraphs, lists and links, in order
 */
@Schema(description = "A section of a legal text")
public record LegalSection(
    @Schema(example = "what-we-collect") String id,
    @Schema(example = "What we collect") String heading,
    List<LegalBlock> blocks) {

  /** Makes the blocks immutable and requires content. */
  public LegalSection {
    if (heading == null || heading.isBlank() || blocks == null || blocks.isEmpty()) {
      throw new IllegalArgumentException("a section needs a heading and blocks");
    }
    blocks = List.copyOf(blocks);
  }
}
