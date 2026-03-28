package com.docgen.controller;

import com.docgen.dto.ApiResponseDto;
import com.docgen.dto.TemplateResponseDto;
import com.docgen.service.TemplateService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * REST Controller for template management.
 *
 * GET /api/templates              → All active templates (JSON list)
 * GET /api/templates/{id}         → Single template by ID (JSON)
 * GET /api/templates/{id}/preview → Raw HTML rendered in browser (UI preview)
 */
@Slf4j
@RestController
@RequestMapping("/api/templates")
@RequiredArgsConstructor
public class TemplateController {

    private final TemplateService templateService;

    /** Returns all active templates as JSON list */
    @GetMapping
    public ResponseEntity<ApiResponseDto<List<TemplateResponseDto>>> getAllTemplates() {
        log.info("GET /api/templates");
        return ResponseEntity.ok(
                ApiResponseDto.success("Templates fetched successfully", templateService.getAllTemplates())
        );
    }

    /** Returns single template metadata by ID */
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponseDto<TemplateResponseDto>> getTemplateById(@PathVariable UUID id) {
        log.info("GET /api/templates/{}", id);
        return ResponseEntity.ok(
                ApiResponseDto.success("Template fetched successfully", templateService.getTemplateById(id))
        );
    }

    /**
     * Returns raw HTML of the template file for browser preview.
     * Open this URL in browser to see how the template looks visually.
     * Template file is loaded from: classpath:templates/pdf/{templateName}.html
     */
    @GetMapping(value = "/{id}/preview", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> previewTemplate(@PathVariable UUID id) {
        log.info("GET /api/templates/{}/preview", id);
        return ResponseEntity.ok(templateService.getTemplateHtmlForPreview(id));
    }
}
