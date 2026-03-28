package com.docgen.service.impl;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.StringTemplateResolver;

import java.io.ByteArrayOutputStream;
import java.util.Map;

/**
 * Service for generating PDF files from HTML templates.
 *
 * Flow:
 * 1. templatePath (from DB) → TemplateFileLoaderService reads HTML file from classpath
 * 2. HTML content + data map → SpringTemplateEngine renders final HTML
 * 3. Rendered HTML → OpenHTMLtoPDF converts to PDF bytes
 * 4. PDF bytes returned → saved to ./Output by consumer
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PdfGeneratorService {

    /**
     * Generates a PDF file from an HTML template string and dynamic data.
     *
     * @param htmlTemplate HTML template content (read from file by TemplateFileLoaderService)
     * @param data         Map of data fields to bind (text, images, tables, numbers, dates)
     * @return PDF as byte array
     * @throws Exception if rendering or PDF conversion fails
     */
    public byte[] generate(String htmlTemplate, Map<String, Object> data) throws Exception {
        log.info("Starting PDF generation with {} data fields", data.size());

        // Step 1: Render Thymeleaf HTML — replace ${variables} with actual data
        String renderedHtml = renderHtmlTemplate(htmlTemplate, data);
        log.debug("HTML template rendered successfully");

        // Step 2: Convert rendered HTML → PDF bytes
        byte[] pdfBytes = convertHtmlToPdf(renderedHtml);
        log.info("PDF generated successfully, size: {} bytes", pdfBytes.length);

        return pdfBytes;
    }

    /**
     * Renders Thymeleaf template by injecting all data fields.
     * Supports: text, numbers, dates, image URLs, th:each loops, th:if conditionals.
     *
     * Uses SpringTemplateEngine (not plain TemplateEngine) to ensure OGNL
     * and Spring expression dependencies are available — avoids NoClassDefFoundError.
     *
     * @param htmlTemplate Raw HTML with Thymeleaf expressions
     * @param data         Key-value map to inject as template variables
     * @return Fully rendered HTML string
     */
    private String renderHtmlTemplate(String htmlTemplate, Map<String, Object> data) {
        // StringTemplateResolver allows processing raw HTML string (not a classpath file path)
        StringTemplateResolver templateResolver = new StringTemplateResolver();
        templateResolver.setTemplateMode(TemplateMode.HTML);
        templateResolver.setCacheable(false);

        // SpringTemplateEngine includes all required OGNL and Spring expression dependencies
        SpringTemplateEngine templateEngine = new SpringTemplateEngine();
        templateEngine.setTemplateResolver(templateResolver);

        // Load all data fields into Thymeleaf context
        Context context = new Context();
        data.forEach(context::setVariable);

        return templateEngine.process(htmlTemplate, context);
    }

    /**
     * Converts fully rendered HTML string to PDF bytes using OpenHTMLtoPDF + PdfBox.
     * Supports: CSS, images via URL, tables, custom fonts, SVG.
     *
     * @param renderedHtml Complete HTML string (after Thymeleaf rendering)
     * @return PDF content as byte array
     * @throws Exception if PDF conversion fails
     */
    private byte[] convertHtmlToPdf(String renderedHtml) throws Exception {
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

        PdfRendererBuilder builder = new PdfRendererBuilder();
        builder.useFastMode();
        builder.withHtmlContent(renderedHtml, null);
        builder.toStream(outputStream);
        builder.run();

        return outputStream.toByteArray();
    }
}
