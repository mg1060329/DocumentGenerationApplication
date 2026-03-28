package com.docgen.service.impl;

import com.docgen.dto.TemplateResponseDto;
import com.docgen.entity.Template;
import com.docgen.repository.TemplateRepository;
import com.docgen.service.TemplateService;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class TemplateServiceImpl implements TemplateService {

    private final TemplateRepository templateRepository;
    private final TemplateFileLoaderService templateFileLoaderService;

    /** Returns all active templates */
    @Override
    public List<TemplateResponseDto> getAllTemplates() {
        log.info("Fetching all active templates");
        List<Template> templates = templateRepository.findByIsActiveTrue();
        log.info("Found {} active templates", templates.size());
        return templates.stream().map(this::mapToDto).collect(Collectors.toList());
    }

    /** Returns a single template by ID */
    @Override
    public TemplateResponseDto getTemplateById(UUID id) {
        log.info("Fetching template with id: {}", id);
        Template template = templateRepository.findById(id)
                .orElseThrow(() -> {
                    log.error("Template not found: {}", id);
                    return new EntityNotFoundException("Template not found: " + id);
                });
        return mapToDto(template);
    }

    /**
     * Returns raw HTML content of a template for browser preview.
     * Reads the actual template file from classpath resources.
     *
     * @param id Template ID
     * @return HTML string for browser rendering
     */
    @Override
    public String getTemplateHtmlForPreview(UUID id) {
        log.info("Loading HTML preview for template id: {}", id);
        Template template = templateRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Template not found: " + id));

        try {
            return templateFileLoaderService.loadHtmlTemplate(template.getTemplatePath());
        } catch (Exception e) {
            log.error("Failed to load template file for preview: {}", template.getTemplatePath(), e);
            throw new RuntimeException("Template file not found: " + template.getTemplatePath());
        }
    }

    private TemplateResponseDto mapToDto(Template template) {
        return TemplateResponseDto.builder()
                .id(template.getId())
                .name(template.getName())
                .description(template.getDescription())
                .type(template.getType())
                .templatePath(template.getTemplatePath())
                .thumbnailUrl(template.getThumbnailUrl())
                .isActive(template.getIsActive())
                .version(template.getVersion())
                .createdAt(template.getCreatedAt())
                .build();
    }
}
