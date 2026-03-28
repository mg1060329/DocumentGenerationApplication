package com.docgen.controller;

import com.docgen.dto.ApiResponseDto;
import com.docgen.dto.GenerateRequestDto;
import com.docgen.dto.GenerateResponseDto;
import com.docgen.dto.JobStatusResponseDto;
import com.docgen.service.GenerationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * REST Controller for document generation.
 *
 * Endpoints:
 * POST /api/generate          → Submit a generation job (returns 200 OK immediately)
 * GET  /api/generate/status/{jobId} → Check status of a generation job
 *
 * Important: POST /api/generate always returns 200 OK immediately.
 * Actual file generation happens asynchronously via RabbitMQ in background.
 */
@Slf4j
@RestController
@RequestMapping("/api/generate")
@RequiredArgsConstructor
public class GenerationController {

    private final GenerationService generationService;

    /**
     * POST /api/generate
     * Submits a document generation request.
     *
     * Flow:
     * 1. Validate request (dataId, templateId, format, fileName)
     * 2. Create job in DB (status = PENDING)
     * 3. Push job to RabbitMQ queue
     * 4. Return 200 OK with jobId immediately
     *
     * Request body:
     * {
     *   "dataId": "uuid of the data record",
     *   "templateId": "uuid of the template",
     *   "format": "PDF" or "EXCEL",
     *   "fileName": "desired output file name (without extension)"
     * }
     */
    @PostMapping
    public ResponseEntity<ApiResponseDto<GenerateResponseDto>> generate(
            @RequestBody GenerateRequestDto request) {
        log.info("POST /api/generate - Generation request received for format: {}, templateId: {}",
                request.getFormat(), request.getTemplateId());

        GenerateResponseDto response = generationService.submitGenerationJob(request);

        return ResponseEntity.ok(
                ApiResponseDto.success("Generation job submitted successfully", response)
        );
    }

    /**
     * GET /api/generate/status/{jobId}
     * Returns the current status of a generation job.
     *
     * Status values:
     * - PENDING    → Job is in queue, not yet picked up
     * - PROCESSING → Consumer is currently generating the file
     * - COMPLETED  → File generated and saved to ./Output (outputFilePath available)
     * - FAILED     → Generation failed (errorMessage available)
     */
    @GetMapping("/status/{jobId}")
    public ResponseEntity<ApiResponseDto<JobStatusResponseDto>> getJobStatus(@PathVariable UUID jobId) {
        log.info("GET /api/generate/status/{} - Checking job status", jobId);
        JobStatusResponseDto status = generationService.getJobStatus(jobId);
        return ResponseEntity.ok(
                ApiResponseDto.success("Job status fetched successfully", status)
        );
    }
}
