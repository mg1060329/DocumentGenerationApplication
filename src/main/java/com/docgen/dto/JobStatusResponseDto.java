package com.docgen.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;
import java.util.UUID;

/** DTO for checking the status of a generation job. */
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class JobStatusResponseDto {
    private UUID jobId;
    private String status;           // PENDING / PROCESSING / COMPLETED / FAILED
    private String outputFilePath;   // Available when COMPLETED
    private String errorMessage;     // Available when FAILED
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
