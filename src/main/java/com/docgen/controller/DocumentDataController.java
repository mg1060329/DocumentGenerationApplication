package com.docgen.controller;

import com.docgen.dto.ApiResponseDto;
import com.docgen.dto.DocumentDataResponseDto;
import com.docgen.service.DocumentDataService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * REST Controller for document data management.
 * This data is used as source for generating PDF/Excel documents.
 *
 * Endpoints:
 * GET /api/data              → Returns all data records
 * GET /api/data/{id}         → Returns a single data record
 * GET /api/data/category/{category} → Returns data filtered by category
 */
@Slf4j
@RestController
@RequestMapping("/api/data")
@RequiredArgsConstructor
public class DocumentDataController {

    private final DocumentDataService documentDataService;

    /**
     * GET /api/data
     * Returns all active data records.
     * User selects a data record first (Step 1 of the generation flow).
     */
    @GetMapping
    public ResponseEntity<ApiResponseDto<List<DocumentDataResponseDto>>> getAllData() {
        log.info("GET /api/data - Fetching all document data records");
        List<DocumentDataResponseDto> dataList = documentDataService.getAllData();
        return ResponseEntity.ok(
                ApiResponseDto.success("Document data fetched successfully", dataList)
        );
    }

    /**
     * GET /api/data/{id}
     * Returns a single data record by ID.
     */
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponseDto<DocumentDataResponseDto>> getDataById(@PathVariable UUID id) {
        log.info("GET /api/data/{} - Fetching data record by id", id);
        DocumentDataResponseDto data = documentDataService.getDataById(id);
        return ResponseEntity.ok(
                ApiResponseDto.success("Document data fetched successfully", data)
        );
    }

    /**
     * GET /api/data/category/{category}
     * Returns data records filtered by category.
     * Example: /api/data/category/FEE_RECEIPT
     * Helps user find relevant data for the document they want to generate.
     */
    @GetMapping("/category/{category}")
    public ResponseEntity<ApiResponseDto<List<DocumentDataResponseDto>>> getDataByCategory(
            @PathVariable String category) {
        log.info("GET /api/data/category/{} - Fetching data by category", category);
        List<DocumentDataResponseDto> dataList = documentDataService.getDataByCategory(category);
        return ResponseEntity.ok(
                ApiResponseDto.success("Document data fetched successfully for category: " + category, dataList)
        );
    }
}
