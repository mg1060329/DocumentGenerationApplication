package com.docgen.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;
import java.util.UUID;

/** DTO for returning document data records in API responses. */
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class DocumentDataResponseDto {
    private UUID id;
    private String title;
    private String category;
    private String dataJson;
    private LocalDateTime createdAt;
}
