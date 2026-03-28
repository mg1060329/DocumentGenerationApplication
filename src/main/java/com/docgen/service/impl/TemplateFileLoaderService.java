package com.docgen.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.util.FileCopyUtils;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;

/**
 * Service responsible for loading template files from classpath resources.
 *
 * Template files are stored in:
 *   src/main/resources/templates/pdf/        → HTML templates for PDF generation
 *   src/main/resources/templates/excel/      → XLSX templates for Excel generation
 *
 * DB stores only the relative path (e.g., "pdf/fee-receipt.html").
 * This service resolves the full classpath path and reads the file content.
 *
 * Benefit of this approach:
 *   - To update a template: just replace the .html or .xlsx file
 *   - No DB change required for template content updates
 *   - Templates can be versioned in Git separately from DB data
 */
@Slf4j
@Service
public class TemplateFileLoaderService {

    @Value("${file.templates.base-path}")
    private String templatesBasePath;

    /**
     * Loads an HTML template file as a String from classpath resources.
     * Used by PdfGeneratorService to get the HTML content for rendering.
     *
     * @param templatePath Relative path stored in DB (e.g., "pdf/fee-receipt.html")
     * @return Full HTML content as String
     * @throws IOException if template file not found or cannot be read
     */
    public String loadHtmlTemplate(String templatePath) throws IOException {
        String fullPath = templatesBasePath + templatePath;
        log.debug("Loading HTML template from classpath: {}", fullPath);

        ClassPathResource resource = new ClassPathResource(fullPath);

        if (!resource.exists()) {
            log.error("HTML template file not found: {}", fullPath);
            throw new IOException("Template file not found: " + fullPath);
        }

        try (Reader reader = new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8)) {
            String content = FileCopyUtils.copyToString(reader);
            log.debug("HTML template loaded successfully: {} ({} chars)", fullPath, content.length());
            return content;
        }
    }

    /**
     * Loads an Excel template file as byte array from classpath resources.
     * Used by ExcelGeneratorService to get the .xlsx template bytes.
     *
     * @param templatePath Relative path stored in DB (e.g., "excel/invoice.xlsx")
     * @return Excel file content as byte array
     * @throws IOException if template file not found or cannot be read
     */
    public byte[] loadExcelTemplate(String templatePath) throws IOException {
        String fullPath = templatesBasePath + templatePath;
        log.debug("Loading Excel template from classpath: {}", fullPath);

        ClassPathResource resource = new ClassPathResource(fullPath);

        if (!resource.exists()) {
            log.error("Excel template file not found: {}", fullPath);
            throw new IOException("Excel template file not found: " + fullPath);
        }

        byte[] bytes = FileCopyUtils.copyToByteArray(resource.getInputStream());
        log.debug("Excel template loaded successfully: {} ({} bytes)", fullPath, bytes.length);
        return bytes;
    }
}