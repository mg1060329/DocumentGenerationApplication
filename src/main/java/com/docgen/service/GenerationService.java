package com.docgen.service;

import com.docgen.dto.GenerateRequestDto;
import com.docgen.dto.GenerateResponseDto;
import com.docgen.dto.JobStatusResponseDto;
import java.util.UUID;

/**
 * Service interface for document generation operations.
 */
public interface GenerationService {

    /**
     * Accepts a generation request, saves job to DB, pushes to RabbitMQ queue.
     * Returns immediately with jobId and PENDING status (async processing).
     */
    GenerateResponseDto submitGenerationJob(GenerateRequestDto request);

    /**
     * Returns the current status of a generation job.
     * Status values: PENDING, PROCESSING, COMPLETED, FAILED
     */
    JobStatusResponseDto getJobStatus(UUID jobId);
}
