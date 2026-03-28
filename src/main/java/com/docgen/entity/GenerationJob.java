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
 * Entity representing a document generation job.
 * Each job is created when the generate API is called,
 * and processed asynchronously via RabbitMQ.
 *
 * Job Lifecycle:
 * PENDING → (RabbitMQ picks up) → PROCESSING → COMPLETED / FAILED
 */
@Entity
@Table(name = "generation_jobs")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GenerationJob {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    /**
     * Reference to the template used for this job.
     * Optional — not required when format is EXCEL (dynamic generation).
     * Required when format is PDF (HTML template needed for rendering).
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "template_id", nullable = true)
    private Template template;

    /** Reference to the data record used for this job */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "data_id", nullable = false)
    private DocumentData documentData;

    /**
     * Output format requested by the user.
     * Values: PDF, EXCEL
     */
    @Column(name = "format", nullable = false)
    private String format;

    /** Desired output file name (without extension) */
    @Column(name = "file_name", nullable = false)
    private String fileName;

    /**
     * Current status of the job.
     * Values: PENDING, PROCESSING, COMPLETED, FAILED
     */
    @Column(name = "status")
    private String status = "PENDING";

    /** Full path of the generated file saved in ./Output directory */
    @Column(name = "output_file_path")
    private String outputFilePath;

    /** Error message if the job failed during processing */
    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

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
