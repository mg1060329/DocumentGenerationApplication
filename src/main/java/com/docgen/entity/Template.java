package com.docgen.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.UpdateTimestamp;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entity representing a document template.
 *
 * Templates are stored as FILES in classpath resources:
 *   PDF templates:   src/main/resources/templates/pdf/
 *   Excel templates: src/main/resources/templates/excel/
 *
 * DB only stores the RELATIVE PATH (loose coupling):
 *   - Update template: just replace file, no DB change needed
 *   - Add template: add file + one DB INSERT
 *   - Remove template: set is_active=false
 *
 * Example paths:
 *   "pdf/fee-receipt.html"
 *   "excel/invoice.xlsx"
 */
@Entity
@Table(name = "templates")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Template {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    /** Display name shown to user */
    @Column(name = "name", nullable = false)
    private String name;

    /** Brief description of template purpose */
    @Column(name = "description")
    private String description;

    /**
     * Supported output format.
     * Values: PDF, EXCEL, BOTH
     */
    @Column(name = "type", nullable = false)
    private String type;

    /**
     * Relative path to template file inside classpath:templates/
     * Examples:
     *   "pdf/fee-receipt.html"   → classpath:templates/pdf/fee-receipt.html
     *   "excel/invoice.xlsx"     → classpath:templates/excel/invoice.xlsx
     */
    @Column(name = "template_path", nullable = false)
    private String templatePath;

    /** Preview thumbnail URL */
    @Column(name = "thumbnail_url")
    private String thumbnailUrl;

    /** Soft delete flag */
    @Column(name = "is_active")
    private Boolean isActive = true;

    /** Template version */
    @Column(name = "version")
    private Integer version = 1;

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
