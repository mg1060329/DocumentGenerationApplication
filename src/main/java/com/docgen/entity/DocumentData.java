package com.docgen.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entity representing the data used to populate a document template.
 * This table stores all test/production data for document generation.
 *
 * Data is stored as JSONB to support all kinds of data:
 * - Text (names, addresses, descriptions)
 * - Numbers (amounts, quantities, percentages)
 * - Dates (receipt date, due date, award date)
 * - Images (logo URLs, signature URLs)
 * - Tables/Lists (fee items, student list, invoice line items)
 */
@Entity
@Table(name = "document_data")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DocumentData {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    /** Descriptive title for this data record (e.g., "Fee Receipt - Rahul Sharma") */
    @Column(name = "title", nullable = false)
    private String title;

    /**
     * Category of the data — used to filter relevant templates.
     * Examples: FEE_RECEIPT, ATTENDANCE, CERTIFICATE, INVOICE
     */
    @Column(name = "category", nullable = false)
    private String category;

    /**
     * All document data stored as JSONB.
     * Supports text, numbers, dates, image URLs, nested objects (tables/lists).
     * This JSON is directly mapped to Thymeleaf template variables during generation.
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "data_json", columnDefinition = "jsonb", nullable = false)
    private String dataJson;

    /** Soft delete flag */
    @Column(name = "is_active")
    private Boolean isActive = true;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }
}
