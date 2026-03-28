package com.docgen.service;

import com.docgen.dto.TemplateResponseDto;
import java.util.List;
import java.util.UUID;

public interface TemplateService {
    List<TemplateResponseDto> getAllTemplates();
    TemplateResponseDto getTemplateById(UUID id);
    /** Returns raw HTML of a template file for browser preview */
    String getTemplateHtmlForPreview(UUID id);
}
