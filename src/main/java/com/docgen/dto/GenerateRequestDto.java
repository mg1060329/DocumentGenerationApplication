package com.docgen.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.UUID;

/**
 * DTO for document generation request.
 * Flow: User selects data → template → format → submits this request.
 */
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class GenerateRequestDto {
    private UUID dataId;        // ID of document data to use
    private UUID templateId;    // ID of template to apply
    private String format;      // PDF or EXCEL
    private String fileName;    // Output file name (without extension)
}
