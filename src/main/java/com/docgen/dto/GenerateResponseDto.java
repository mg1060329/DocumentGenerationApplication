package com.docgen.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.UUID;

/**
 * DTO returned immediately after generation request is accepted.
 * Processing happens asynchronously via RabbitMQ.
 * Use jobId to track status via GET /api/jobs/{jobId}
 */
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class GenerateResponseDto {
    private UUID jobId;
    private String status;      // Always PENDING on initial response
    private String message;
}
