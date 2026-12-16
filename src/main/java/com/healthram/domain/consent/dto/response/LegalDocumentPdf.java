/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.consent.dto.response;

/**
 * A legal text rendered as a PDF.
 *
 * @param content the PDF
 * @param fileName a file name for the download, for example {@code healthram-privacy-1.0-en.pdf}
 * @param contentHash the text's hash, for the ETag
 */
public record LegalDocumentPdf(byte[] content, String fileName, String contentHash) {}
