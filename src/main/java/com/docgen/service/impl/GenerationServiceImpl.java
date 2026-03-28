package com.docgen.service.impl;

import com.docgen.dto.GenerateRequestDto;
import com.docgen.dto.GenerateResponseDto;
import com.docgen.dto.GenerationJobMessage;
import com.docgen.dto.JobStatusResponseDto;
import com.docgen.entity.DocumentData;
import com.docgen.entity.GenerationJob;
import com.docgen.entity.Template;
import com.docgen.repository.DocumentDataRepository;
import com.docgen.repository.GenerationJobRepository;
import com.docgen.repository.TemplateRepository;
import com.docgen.service.GenerationService;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Core service for handling document generation requests.
 *
 * Responsibilities:
 * 1. Validate dataId (always required)
 * 2. Validate templateId only if provided (optional for both PDF and EXCEL)
 * 3. Create a GenerationJob record (status = PENDING)
 * 4. Push job message to the appropriate RabbitMQ queue (PDF or Excel)
 * 5. Return 200 OK immediately with jobId — processing is async
 *
 * templateId behavior:
 * - Provided → template fetched from DB and applied during generation
 * - Not provided → file generated directly from data (dynamic generation)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GenerationServiceImpl implements GenerationService {

    private final GenerationJobRepository generationJobRepository;
    private final TemplateRepository templateRepository;
    private final DocumentDataRepository documentDataRepository;
    private final RabbitTemplate rabbitTemplate;

    @Value("${rabbitmq.exchange}")
    private String exchange;

    @Value("${rabbitmq.routing.key.pdf}")
    private String pdfRoutingKey;

    @Value("${rabbitmq.routing.key.excel}")
    private String excelRoutingKey;

    /**
     * Submits a document generation job.
     *
     * Steps:
     * 1. If templateId provided → fetch Template from DB (validate it exists)
     * 2. Validate dataId → fetch DocumentData from DB
     * 3. Create GenerationJob in DB with status = PENDING
     * 4. Build GenerationJobMessage and push to RabbitMQ
     * 5. Return jobId and PENDING status to caller (200 OK)
     *
     * @param request Contains dataId, format, fileName (templateId is optional)
     * @return GenerateResponseDto with jobId and PENDING status
     */
    @Override
    public GenerateResponseDto submitGenerationJob(GenerateRequestDto request) {
        log.info("Received generation request - templateId: {}, dataId: {}, format: {}",
                request.getTemplateId(), request.getDataId(), request.getFormat());

        // Step 1: templateId is optional — fetch only if provided
        Template template = null;
        if (request.getTemplateId() != null) {
            template = templateRepository.findById(request.getTemplateId())
                    .orElseThrow(() -> {
                        log.error("Template not found with id: {}", request.getTemplateId());
                        return new EntityNotFoundException("Template not found with id: " + request.getTemplateId());
                    });
            log.info("Template found: {}", template.getName());
        } else {
            log.info("No templateId provided — file will be generated dynamically from data");
        }

        // Step 2: dataId is always required — validate it exists in DB
        DocumentData documentData = documentDataRepository.findById(request.getDataId())
                .orElseThrow(() -> {
                    log.error("Document data not found with id: {}", request.getDataId());
                    return new EntityNotFoundException("Document data not found with id: " + request.getDataId());
                });

        // Step 3: Create GenerationJob in DB with PENDING status
        GenerationJob job = GenerationJob.builder()
                .template(template)           // null if templateId not provided
                .documentData(documentData)
                .format(request.getFormat().toUpperCase())
                .fileName(request.getFileName())
                .status("PENDING")
                .build();
        job = generationJobRepository.save(job);
        log.info("Generation job created with id: {}, status: PENDING", job.getId());

        // Step 4: Build message and push to RabbitMQ queue
        GenerationJobMessage message = GenerationJobMessage.builder()
                .jobId(job.getId())
                .templateId(template != null ? template.getId() : null)  // null if no template
                .dataId(documentData.getId())
                .format(request.getFormat().toUpperCase())
                .fileName(request.getFileName())
                .build();

        // Route to PDF queue or Excel queue based on format
        String routingKey = "PDF".equalsIgnoreCase(request.getFormat()) ? pdfRoutingKey : excelRoutingKey;
        rabbitTemplate.convertAndSend(exchange, routingKey, message);
        log.info("Job {} pushed to RabbitMQ with routing key: {}", job.getId(), routingKey);

        // Step 5: Return immediately with 200 OK — processing happens in background
        return GenerateResponseDto.builder()
                .jobId(job.getId())
                .status("PENDING")
                .message("Document generation job submitted successfully. Use jobId to track status.")
                .build();
    }

    /**
     * Returns the current status of a generation job.
     * Client can poll this endpoint to check if file is ready.
     *
     * @param jobId UUID of the generation job
     * @return JobStatusResponseDto with status, outputFilePath (if COMPLETED), or errorMessage (if FAILED)
     */
    @Override
    public JobStatusResponseDto getJobStatus(UUID jobId) {
        log.info("Fetching status for job id: {}", jobId);
        GenerationJob job = generationJobRepository.findById(jobId)
                .orElseThrow(() -> {
                    log.error("Generation job not found with id: {}", jobId);
                    return new EntityNotFoundException("Generation job not found with id: " + jobId);
                });

        return JobStatusResponseDto.builder()
                .jobId(job.getId())
                .status(job.getStatus())
                .outputFilePath(job.getOutputFilePath())
                .errorMessage(job.getErrorMessage())
                .createdAt(job.getCreatedAt())
                .updatedAt(job.getUpdatedAt())
                .build();
    }
}
