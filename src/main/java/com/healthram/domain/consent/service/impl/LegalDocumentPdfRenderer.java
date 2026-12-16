/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.consent.service.impl;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.font.FontRenderContext;
import java.awt.font.LineBreakMeasurer;
import java.awt.font.TextAttribute;
import java.awt.font.TextLayout;
import java.awt.geom.AffineTransform;
import java.awt.geom.PathIterator;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.text.AttributedString;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.interactive.action.PDActionURI;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDBorderStyleDictionary;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import com.healthram.domain.consent.dto.response.LegalBlock;
import com.healthram.domain.consent.dto.response.LegalDocumentResponse;

/**
 * Draws a legal text as an A4 PDF, on request, from the same sections the apps show.
 *
 * <p><b>Why the text is drawn as shapes.</b> Hindi and Odia need shaping: letters join into
 * conjuncts and vowel signs move. PDF libraries shape few scripts (PDFBox: not Odia), so the JDK's
 * own text engine, which shapes every script, lays out each line, and the glyph outlines are
 * written to the PDF. The result looks right in every viewer; the trade-off is that the text cannot
 * be selected in the PDF. The apps show the same text natively, so nothing is lost for the reader.
 *
 * <p>Fonts are Noto Sans for Latin, Devanagari and Odia (SIL Open Font License, see {@code
 * fonts/OFL.txt}); each character uses the first font that has it, so mixed text works.
 */
@Component
class LegalDocumentPdfRenderer {

  private static final PDRectangle PAGE = PDRectangle.A4;
  private static final float MARGIN_X = 56;
  private static final float MARGIN_TOP = 56;
  private static final float MARGIN_BOTTOM = 64;
  private static final float WIDTH = PAGE.getWidth() - 2 * MARGIN_X;

  private static final float TITLE_SIZE = 20;
  private static final float HEADING_SIZE = 12.5f;
  private static final float BODY_SIZE = 10.5f;
  private static final float SMALL_SIZE = 8.5f;
  private static final float LINE_SPACING = 1.35f;
  private static final float LIST_INDENT = 16;

  private static final Color INK = new Color(0x1F, 0x29, 0x37);
  private static final Color MUTED = new Color(0x6B, 0x72, 0x80);
  private static final Color LINK = new Color(0x1D, 0x4E, 0xD8);

  private static final DateTimeFormatter DATE =
      DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH).withZone(ZoneOffset.UTC);

  private static final FontRenderContext FRC = new FontRenderContext(null, true, true);

  private final List<Font> regular;
  private final List<Font> bold;

  /** Loads the fonts once; a missing font stops the application from starting. */
  LegalDocumentPdfRenderer() {
    regular =
        List.of(
            load("NotoSans-Regular"),
            load("NotoSansDevanagari-Regular"),
            load("NotoSansOriya-Regular"));
    bold =
        List.of(load("NotoSans-Bold"), load("NotoSansDevanagari-Bold"), load("NotoSansOriya-Bold"));
  }

  /**
   * Renders a document.
   *
   * @param document the version, with its sections
   * @return the PDF
   */
  byte[] render(LegalDocumentResponse document) {
    try (var pdf = new PDDocument()) {
      describe(pdf, document);
      var writer = new Writer(pdf);
      writer.text(document.title(), bold, TITLE_SIZE, INK, 0);
      if (document.subtitle() != null && !document.subtitle().isBlank()) {
        writer.text(document.subtitle(), regular, BODY_SIZE, MUTED, 0);
      }
      writer.text(
          "Version " + document.version() + " · published " + DATE.format(document.publishedAt()),
          regular,
          SMALL_SIZE,
          MUTED,
          0);
      writer.space(14);
      for (var section : document.sections()) {
        writer.keepWithNext(HEADING_SIZE * 5);
        writer.text(section.heading(), bold, HEADING_SIZE, INK, 0);
        writer.space(3);
        for (var block : section.blocks()) {
          block(writer, block);
          writer.space(5);
        }
        writer.space(8);
      }
      writer.finish(footer(document), regular);
      var out = new ByteArrayOutputStream(32 * 1024);
      pdf.save(out);
      return out.toByteArray();
    } catch (IOException e) {
      throw new UncheckedIOException("could not render " + document.id(), e);
    }
  }

  private void block(Writer writer, LegalBlock block) throws IOException {
    switch (block) {
      case LegalBlock.Paragraph p -> writer.text(p.text(), regular, BODY_SIZE, INK, 0);
      case LegalBlock.ListBlock list -> {
        for (int i = 0; i < list.items().size(); i++) {
          var marker = list.style() == LegalBlock.ListStyle.NUMBERED ? (i + 1) + "." : "•";
          writer.listItem(marker, list.items().get(i), regular, BODY_SIZE, INK);
        }
      }
      case LegalBlock.Link link -> {
        var areas = writer.text(link.text(), regular, BODY_SIZE, LINK, 0);
        writer.link(areas, link.href().toString());
      }
    }
  }

  private static String footer(LegalDocumentResponse document) {
    return "HealthRam · " + document.title() + " · " + document.version();
  }

  private static void describe(PDDocument pdf, LegalDocumentResponse document) {
    var info = new PDDocumentInformation();
    info.setTitle(document.title());
    info.setAuthor("HealthRam");
    info.setSubject(
        document.type() + " " + document.version() + " (" + document.languageCode() + ")");
    // The publication date, not the rendering time: the same version gives the same PDF.
    var published = new GregorianCalendar(TimeZone.getTimeZone(ZoneOffset.UTC));
    published.setTimeInMillis(document.publishedAt().toEpochMilli());
    info.setCreationDate(published);
    info.setModificationDate((Calendar) published.clone());
    pdf.setDocumentInformation(info);
    pdf.getDocumentCatalog().setLanguage(document.languageCode());
  }

  private static Font load(String name) {
    var resource = new ClassPathResource("fonts/" + name + ".ttf");
    try (var in = resource.getInputStream()) {
      return Font.createFont(Font.TRUETYPE_FONT, in);
    } catch (IOException | FontFormatException e) {
      throw new IllegalStateException("font " + name + " could not be loaded", e);
    }
  }

  /**
   * Gives each character the first font that has it, keeping a run in its font while it can, so
   * spaces and marks stay with the letters they belong to.
   */
  private static AttributedString styled(String text, List<Font> fonts, float size) {
    var styled = new AttributedString(text);
    Font current = null;
    int runStart = 0;
    for (int i = 0; i < text.length(); ) {
      int codePoint = text.codePointAt(i);
      if (current == null || !current.canDisplay(codePoint)) {
        var next =
            fonts.stream().filter(f -> f.canDisplay(codePoint)).findFirst().orElse(fonts.get(0));
        if (current != null && next != current) {
          styled.addAttribute(TextAttribute.FONT, current.deriveFont(size), runStart, i);
          runStart = i;
        }
        current = next;
      }
      i += Character.charCount(codePoint);
    }
    styled.addAttribute(TextAttribute.FONT, current.deriveFont(size), runStart, text.length());
    return styled;
  }

  /** An area on a page, in PDF coordinates, for a link. */
  private record Area(PDPage page, PDRectangle rectangle) {}

  /** Lays out text top to bottom, adding pages as needed. */
  private static final class Writer {

    private final PDDocument pdf;
    private PDPage page;
    private PDPageContentStream content;
    private float y;

    Writer(PDDocument pdf) throws IOException {
      this.pdf = pdf;
      newPage();
    }

    List<Area> text(String text, List<Font> fonts, float size, Color color, float indent)
        throws IOException {
      return paragraph(text, fonts, size, color, MARGIN_X + indent, WIDTH - indent);
    }

    void listItem(String marker, String text, List<Font> fonts, float size, Color color)
        throws IOException {
      var markerLayout = new TextLayout(styled(marker, fonts, size).getIterator(), FRC);
      ensure(markerLayout.getAscent() + markerLayout.getDescent());
      float baseline = y + markerLayout.getAscent();
      draw(markerLayout, MARGIN_X + 2, baseline, color);
      paragraph(text, fonts, size, color, MARGIN_X + LIST_INDENT, WIDTH - LIST_INDENT);
      y += 2;
    }

    void space(float points) {
      y += points;
    }

    /** Starts a new page if less than this much room is left, so a heading is not left alone. */
    void keepWithNext(float points) throws IOException {
      if (y + points > PAGE.getHeight() - MARGIN_BOTTOM) {
        newPage();
      }
    }

    void link(List<Area> areas, String uri) throws IOException {
      for (var area : areas) {
        var link = new PDAnnotationLink();
        link.setRectangle(area.rectangle());
        var action = new PDActionURI();
        action.setURI(uri);
        link.setAction(action);
        var border = new PDBorderStyleDictionary();
        border.setWidth(0);
        link.setBorderStyle(border);
        area.page().getAnnotations().add(link);
      }
    }

    void finish(String footer, List<Font> fonts) throws IOException {
      content.close();
      int total = pdf.getNumberOfPages();
      for (int i = 0; i < total; i++) {
        page = pdf.getPage(i);
        try (var stream =
            new PDPageContentStream(pdf, page, PDPageContentStream.AppendMode.APPEND, true, true)) {
          content = stream;
          var text = footer + " · " + (i + 1) + "/" + total;
          var layout = new TextLayout(styled(text, fonts, SMALL_SIZE).getIterator(), FRC);
          draw(layout, MARGIN_X, PAGE.getHeight() - MARGIN_BOTTOM / 2, MUTED);
        }
      }
    }

    private List<Area> paragraph(
        String text, List<Font> fonts, float size, Color color, float x, float width)
        throws IOException {
      var areas = new ArrayList<Area>();
      var measurer = new LineBreakMeasurer(styled(text, fonts, size).getIterator(), FRC);
      while (measurer.getPosition() < text.length()) {
        var line = measurer.nextLayout(width);
        float height = line.getAscent() + line.getDescent();
        ensure(height);
        float baseline = y + line.getAscent();
        draw(line, x, baseline, color);
        areas.add(
            new Area(
                page,
                new PDRectangle(x, PAGE.getHeight() - y - height, line.getAdvance(), height)));
        y += (height + line.getLeading()) * LINE_SPACING;
      }
      return areas;
    }

    private void ensure(float height) throws IOException {
      if (y + height > PAGE.getHeight() - MARGIN_BOTTOM) {
        newPage();
      }
    }

    private void newPage() throws IOException {
      if (content != null) {
        content.close();
      }
      page = new PDPage(PAGE);
      pdf.addPage(page);
      content = new PDPageContentStream(pdf, page);
      y = MARGIN_TOP;
    }

    /** Fills the line's glyph outlines at a baseline, flipping into PDF coordinates. */
    private void draw(TextLayout line, float x, float baseline, Color color) throws IOException {
      var transform = new AffineTransform(1, 0, 0, -1, 0, PAGE.getHeight());
      transform.translate(x, baseline);
      var path = line.getOutline(transform).getPathIterator(null);
      var c = new float[6];
      float lastX = 0;
      float lastY = 0;
      content.setNonStrokingColor(color);
      while (!path.isDone()) {
        switch (path.currentSegment(c)) {
          case PathIterator.SEG_MOVETO -> {
            content.moveTo(c[0], c[1]);
            lastX = c[0];
            lastY = c[1];
          }
          case PathIterator.SEG_LINETO -> {
            content.lineTo(c[0], c[1]);
            lastX = c[0];
            lastY = c[1];
          }
          case PathIterator.SEG_QUADTO -> {
            // A quadratic curve as the equivalent cubic.
            content.curveTo(
                lastX + 2f / 3 * (c[0] - lastX),
                lastY + 2f / 3 * (c[1] - lastY),
                c[2] + 2f / 3 * (c[0] - c[2]),
                c[3] + 2f / 3 * (c[1] - c[3]),
                c[2],
                c[3]);
            lastX = c[2];
            lastY = c[3];
          }
          case PathIterator.SEG_CUBICTO -> {
            content.curveTo(c[0], c[1], c[2], c[3], c[4], c[5]);
            lastX = c[4];
            lastY = c[5];
          }
          case PathIterator.SEG_CLOSE -> content.closePath();
          default -> throw new IllegalStateException("unknown path segment");
        }
        path.next();
      }
      content.fill();
    }
  }
}
