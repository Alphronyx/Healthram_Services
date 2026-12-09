/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.billing.entity;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.healthram.common.audit.AuditableEntity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** TODO: Add full field set when DB schema is confirmed. */
@Entity
@Table(name = "invoices", schema = "healthram")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Invoice extends AuditableEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  @Column(name = "id", updatable = false, nullable = false)
  private UUID id;

  @Column(name = "invoice_number", nullable = false, unique = true, length = 50)
  private String invoiceNumber;

  @Column(name = "order_id", nullable = false)
  private UUID orderId;

  @Column(name = "patient_id", nullable = false)
  private UUID patientId;

  @Column(name = "pharmacy_id")
  private UUID pharmacyId;

  @Column(name = "taxable_value", precision = 10, scale = 2)
  private BigDecimal taxableValue;

  @Column(name = "cgst_amount", precision = 10, scale = 2)
  private BigDecimal cgstAmount;

  @Column(name = "sgst_amount", precision = 10, scale = 2)
  private BigDecimal sgstAmount;

  @Column(name = "total_amount", precision = 10, scale = 2)
  private BigDecimal totalAmount;

  @Column(name = "s3_pdf_key", length = 500)
  private String s3PdfKey;
}
