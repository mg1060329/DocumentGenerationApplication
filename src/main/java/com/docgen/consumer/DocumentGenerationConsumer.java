package com.docgen.consumer;

import com.docgen.dto.GenerationJobMessage;
import com.docgen.entity.DocumentData;
import com.docgen.entity.GenerationJob;
import com.docgen.entity.Template;
import com.docgen.repository.DocumentDataRepository;
import com.docgen.repository.GenerationJobRepository;
import com.docgen.repository.TemplateRepository;
import com.docgen.service.impl.ExcelGeneratorService;
import com.docgen.service.impl.ExcelTemplateService;
import com.docgen.service.impl.PdfGeneratorService;
import com.docgen.service.impl.TemplateFileLoaderService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Map;

/**
 * RabbitMQ consumer that processes document generation jobs asynchronously.
 *
 * Two listeners:
 *   pdfGenerationListener   → listens to PDF queue
 *   excelGenerationListener → listens to Excel queue
 *
 * Job lifecycle:
 *   PENDING → PROCESSING → COMPLETED (file saved to ./Output)
 *   PENDING → PROCESSING → FAILED    (error saved to DB)
 *
 * Flow:
 *   PDF   → TemplateFileLoaderService loads HTML template → PdfGeneratorService generates PDF
 *   EXCEL → TemplateFileLoaderService loads XLSX template → ExcelTemplateService fills data → .xlsx saved
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DocumentGenerationConsumer {

    private final GenerationJobRepository generationJobRepository;
    private final TemplateRepository templateRepository;
    private final DocumentDataRepository documentDataRepository;
    private final PdfGeneratorService pdfGeneratorService;
    private final ExcelGeneratorService excelGeneratorService;       // fallback dynamic generator
    private final ExcelTemplateService excelTemplateService;         // template-based Excel generator
    private final TemplateFileLoaderService templateFileLoaderService;
    private final ObjectMapper objectMapper;

    @Value("${file.output.path}")
    private String outputPath;

    // ============================================
    // PDF Queue Listener
    // ============================================

    @RabbitListener(queues = "${rabbitmq.queue.pdf}")
    public void pdfGenerationListener(GenerationJobMessage message) {
        log.info("PDF job received — jobId: {}", message.getJobId());
        processJob(message, "PDF");
    }

    // ============================================
    // Excel Queue Listener
    // ============================================

    @RabbitListener(queues = "${rabbitmq.queue.excel}")
    public void excelGenerationListener(GenerationJobMessage message) {
        log.info("Excel job received — jobId: {}", message.getJobId());
        processJob(message, "EXCEL");
    }

    // ============================================
    // Core Processing Logic
    // ============================================

    /**
     * Processes a generation job end-to-end.
     *
     * Steps:
     * 1. Mark job as PROCESSING
     * 2. Fetch Template and DocumentData from DB
     * 3. Parse JSON data into Map
     * 4a. PDF  → load HTML template → PdfGeneratorService
     * 4b. EXCEL → load XLSX template → ExcelTemplateService.generateFromTemplate()
     *           → if no xlsx template found → fallback to ExcelGeneratorService.generateDynamic()
     * 5. Save file to outputPath directory
     * 6. Mark job as COMPLETED
     * On error → mark as FAILED
     */
    private void processJob(GenerationJobMessage message, String format) {

        GenerationJob job = generationJobRepository.findById(message.getJobId()).orElse(null);
        if (job == null) {
            log.error("Job not found — jobId: {}. Skipping.", message.getJobId());
            return;
        }

        // Step 1: Mark as PROCESSING
        job.setStatus("PROCESSING");
        generationJobRepository.save(job);
        log.info("Job {} → PROCESSING", job.getId());

        try {
            // Step 2: Fetch template + data from DB
            Template template = templateRepository.findById(message.getTemplateId())
                    .orElseThrow(() -> new RuntimeException("Template not found: " + message.getTemplateId()));

            DocumentData documentData = documentDataRepository.findById(message.getDataId())
                    .orElseThrow(() -> new RuntimeException("DocumentData not found: " + message.getDataId()));

            // Step 3: Parse JSON → Map
            Map<String, Object> dataMap = objectMapper.readValue(
                    documentData.getDataJson(),
                    new TypeReference<Map<String, Object>>() {}
            );
            log.debug("Parsed {} fields from JSON for job: {}", dataMap.size(), job.getId());

            // Step 4: Generate file based on format
            byte[] fileBytes;
            String fileExtension;

            if ("PDF".equalsIgnoreCase(format)) {
                // PDF: load HTML template from classpath/templates/pdf/
                log.info("Loading HTML template: {}", template.getTemplatePath());
                String htmlContent = templateFileLoaderService.loadHtmlTemplate(template.getTemplatePath());
                fileBytes = pdfGeneratorService.generate(htmlContent, dataMap);
                fileExtension = ".pdf";
                log.info("PDF generated for job: {}", job.getId());

            } else {
                // EXCEL: try template-based first, fallback to dynamic
                // TemplateFileLoaderService throws IOException if template not found
                String xlsxTemplatePath = resolveExcelTemplatePath(template.getTemplatePath());
                log.info("Loading Excel template: {}", xlsxTemplatePath);

                byte[] templateBytes;
                try {
                    templateBytes = templateFileLoaderService.loadExcelTemplate(xlsxTemplatePath);

                    // Guard: 0 bytes = file exists in classpath but is empty (not a valid xlsx)
                    if (templateBytes == null || templateBytes.length == 0) {
                        log.warn("Excel template '{}' is empty (0 bytes) — falling back to dynamic generation",
                                xlsxTemplatePath);
                        fileBytes = excelGeneratorService.generateDynamic(dataMap);
                    } else {
                        // Valid template found → fill {{placeholders}} with actual data
                        log.info("Excel template found ({} bytes) — using template-based generation for job: {}",
                                templateBytes.length, job.getId());
                        fileBytes = excelTemplateService.generateFromTemplate(
                                templateBytes,
                                documentData.getDataJson()
                        );
                    }
                } catch (IOException e) {
                    // Template file not found → fallback to dynamic generation
                    log.warn("Excel template '{}' not found — falling back to dynamic generation. Reason: {}",
                            xlsxTemplatePath, e.getMessage());
                    fileBytes = excelGeneratorService.generateDynamic(dataMap);
                }

                fileExtension = ".xlsx";
                log.info("Excel generated for job: {}", job.getId());
            }

            // Step 5: Save file to output directory
            String outputFilePath = saveFileToOutput(message.getFileName(), fileExtension, fileBytes);
            log.info("File saved: {}", outputFilePath);

            // Step 6: Mark COMPLETED
            job.setStatus("COMPLETED");
            job.setOutputFilePath(outputFilePath);
            generationJobRepository.save(job);
            log.info("Job {} → COMPLETED. Output: {}", job.getId(), outputFilePath);

        } catch (Exception e) {
            log.error("Job {} → FAILED: {}", job.getId(), e.getMessage(), e);
            job.setStatus("FAILED");
            job.setErrorMessage(e.getMessage());
            generationJobRepository.save(job);
        }
    }

    // ============================================
    // Helpers
    // ============================================

    /**
     * Resolves the Excel template path from the DB templatePath.
     *
     * DB stores paths like "invoice.jrxml" or "invoice.xlsx"
     * Excel templates live in classpath:templates/excel/
     *
     * Logic:
     *   "invoice.jrxml" → "invoice.xlsx"
     *   "invoice.xlsx"  → "invoice.xlsx"  (already correct)
     */
    private String resolveExcelTemplatePath(String dbTemplatePath) {
        if (dbTemplatePath == null) return null;
        // Replace .jrxml extension with .xlsx if needed
        if (dbTemplatePath.endsWith(".jrxml")) {
            return dbTemplatePath.replace(".jrxml", ".xlsx");
        }
        return dbTemplatePath;
    }

    /**
     * Saves generated file bytes to the output directory.
     *
     * @param fileName      File name without extension
     * @param fileExtension .pdf or .xlsx
     * @param fileBytes     Generated content
     * @return Full path of saved file
     */
    private String saveFileToOutput(String fileName, String fileExtension, byte[] fileBytes) throws Exception {
        Files.createDirectories(Paths.get(outputPath));
        String fullPath = outputPath + File.separator + fileName + fileExtension;
        try (FileOutputStream fos = new FileOutputStream(fullPath)) {
            fos.write(fileBytes);
        }
        return fullPath;
    }
}