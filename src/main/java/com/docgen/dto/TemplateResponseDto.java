package com.docgen.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * DTO for returning template details in API responses.
 * templatePath is included so client knows which file the template uses.
 * Actual HTML preview is served via GET /api/templates/{id}/preview endpoint.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TemplateResponseDto {
    private UUID id;
    private String name;
    private String description;
    private String type;           // PDF / EXCEL / BOTH
    private String templatePath;   // e.g., "pdf/fee-receipt.html"
    private String thumbnailUrl;
    private Boolean isActive;
    private Integer version;
    private LocalDateTime createdAt;
}
