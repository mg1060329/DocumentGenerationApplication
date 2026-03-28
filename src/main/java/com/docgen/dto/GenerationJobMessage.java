package com.docgen.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.io.Serializable;
import java.util.UUID;

/**
 * Message DTO pushed to RabbitMQ queue for async document generation.
 * This object carries all information needed by the consumer to generate the file.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GenerationJobMessage implements Serializable {

    /** Job ID — used to update job status in DB after processing */
    private UUID jobId;

    /** Template ID to fetch HTML/Excel template from DB */
    private UUID templateId;

    /** Data ID to fetch JSON data from DB */
    private UUID dataId;

    /** File format: PDF or EXCEL */
    private String format;

    /** Output file name (without extension) */
    private String fileName;
}
