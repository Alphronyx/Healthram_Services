/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.consent.dto.response;

import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.annotation.JsonValue;

import io.swagger.v3.oas.annotations.media.DiscriminatorMapping;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * One block of a legal text. Only these three kinds exist, and none carries markup, so every app
 * draws them with its own fonts, colours and text size, and no script can be injected.
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
  @JsonSubTypes.Type(value = LegalBlock.Paragraph.class, name = "paragraph"),
  @JsonSubTypes.Type(value = LegalBlock.ListBlock.class, name = "list"),
  @JsonSubTypes.Type(value = LegalBlock.Link.class, name = "link")
})
@Schema(
    description = "A paragraph, a list or a link",
    discriminatorProperty = "type",
    discriminatorMapping = {
      @DiscriminatorMapping(value = "paragraph", schema = LegalBlock.Paragraph.class),
      @DiscriminatorMapping(value = "list", schema = LegalBlock.ListBlock.class),
      @DiscriminatorMapping(value = "link", schema = LegalBlock.Link.class)
    },
    oneOf = {LegalBlock.Paragraph.class, LegalBlock.ListBlock.class, LegalBlock.Link.class})
public sealed interface LegalBlock {

  /**
   * Plain text.
   *
   * @param text the paragraph
   */
  @Schema(name = "LegalParagraph", description = "A paragraph of plain text")
  record Paragraph(@Schema(example = "Encrypted and stored in India.") String text)
      implements LegalBlock {

    /** Requires text. */
    public Paragraph {
      requireText(text);
    }
  }

  /**
   * A bulleted or numbered list.
   *
   * @param style bullets or numbers
   * @param items the items, plain text
   */
  @Schema(name = "LegalList", description = "A bulleted or numbered list")
  record ListBlock(ListStyle style, List<String> items) implements LegalBlock {

    /** Requires items; bullets when no style is given. */
    public ListBlock {
      if (items == null || items.isEmpty()) {
        throw new IllegalArgumentException("a list needs items");
      }
      items.forEach(LegalBlock::requireText);
      items = List.copyOf(items);
      style = style == null ? ListStyle.BULLET : style;
    }
  }

  /**
   * A tappable link: a web page, an e-mail address or a phone number.
   *
   * @param text what to show
   * @param href {@code https:}, {@code mailto:} or {@code tel:}
   */
  @Schema(name = "LegalLink", description = "A link to a web page, e-mail address or phone number")
  record Link(
      @Schema(example = "grievance@healthram.example") String text,
      @Schema(example = "mailto:grievance@healthram.example") URI href)
      implements LegalBlock {

    private static final Set<String> SCHEMES = Set.of("https", "mailto", "tel");

    /** Allows only safe schemes, so a link can never run script or open a local file. */
    public Link {
      requireText(text);
      if (href == null
          || href.getScheme() == null
          || !SCHEMES.contains(href.getScheme().toLowerCase(Locale.ROOT))) {
        throw new IllegalArgumentException("a link must be https, mailto or tel");
      }
    }
  }

  /** How a list is marked. */
  enum ListStyle {
    /** With bullets. */
    BULLET,
    /** Numbered 1, 2, 3. */
    NUMBERED;

    /**
     * Returns the stored and sent value.
     *
     * @return {@code bullet} or {@code numbered}
     */
    @JsonValue
    public String value() {
      return name().toLowerCase(Locale.ROOT);
    }
  }

  private static void requireText(String text) {
    if (text == null || text.isBlank()) {
      throw new IllegalArgumentException("text is required");
    }
  }
}
