package com.docgen.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.util.*;

/**
 * Fallback Excel generator — used when no .xlsx template file exists for a document type.
 *
 * Generates a professional Excel file directly from JSON data (no template needed).
 *
 * Layout:
 *   ┌─────────────────────────────────┐
 *   │        GENERATED DOCUMENT       │  ← title row
 *   ├──────────────────┬──────────────┤
 *   │ COMPANY INFO     │ INVOICE INFO │  ← simple fields grouped by camelCase prefix
 *   │ Field │ Value    │ Field│ Value │
 *   │ ...   │ ...      │ ...  │ ...  │
 *   ├────────────────────────────────-┤
 *   │ ITEMS                           │  ← list fields as full column table
 *   │ Description │ Qty │ Price│ Total│
 *   │ Web Dev     │ 1   │ ...  │ ...  │
 *   └─────────────────────────────────┘
 *
 * Grouping logic:
 *   Fields starting with same prefix (e.g. "company") → one section table
 *   List fields   → own column table each
 *   Nested Maps   → own key-value table each
 *
 * When is this used?
 *   DocumentGenerationConsumer tries ExcelTemplateService first.
 *   If no .xlsx template found → falls back to this service.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExcelGeneratorService {

    private final ObjectMapper objectMapper;

    /**
     * Template-based entry point (delegates to dynamic generation).
     * Kept for backward compatibility.
     */
    public byte[] generateFromTemplate(byte[] templateBytes,
                                       Map<String, Object> data) throws Exception {
        log.info("ExcelGeneratorService.generateFromTemplate called — using dynamic generation, fields: {}", data.size());
        return build(data);
    }

    /**
     * Dynamic generation — builds Excel from data map with no template.
     */
    public byte[] generateDynamic(Map<String, Object> data) throws Exception {
        log.info("Dynamic Excel generation — {} fields", data.size());
        return build(data);
    }

    // ============================================================
    // Core Builder
    // ============================================================

    private byte[] build(Map<String, Object> data) throws Exception {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Document");
            Styles s = new Styles(workbook);
            int row = 0;

            // Title row
            row = writeTitle(sheet, s, row);
            row++; // blank row

            // Step 1: Group simple fields by camelCase prefix → key-value section tables
            Map<String, Map<String, Object>> groups = groupSimpleFields(data);
            for (Map.Entry<String, Map<String, Object>> group : groups.entrySet()) {
                row = writeSectionTable(sheet, s, group.getKey(), group.getValue(), row);
                row++; // blank row between sections
            }

            // Step 2: List fields → column tables (like a proper data table)
            for (Map.Entry<String, Object> entry : data.entrySet()) {
                if (entry.getValue() instanceof List<?> list && !list.isEmpty()) {
                    row = writeListTable(sheet, s, entry.getKey(), list, row);
                    row++;
                }
            }

            // Step 3: Nested Map fields → key-value tables
            for (Map.Entry<String, Object> entry : data.entrySet()) {
                if (entry.getValue() instanceof Map<?, ?> map) {
                    row = writeNestedMapTable(sheet, s, entry.getKey(), map, row);
                    row++;
                }
            }

            // Auto-size columns for readability
            for (int i = 0; i <= 6; i++) {
                sheet.autoSizeColumn(i);
            }

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            workbook.write(out);
            log.info("Excel built — {} bytes", out.size());
            return out.toByteArray();
        }
    }

    // ============================================================
    // Grouping Logic
    // ============================================================

    /**
     * Groups simple (non-List, non-Map) fields by their camelCase prefix.
     *
     * Examples:
     *   "companyName", "companyEmail" → "Company" group
     *   "clientName", "clientAddress" → "Client" group
     *   "invoiceNo", "invoiceDate"    → "Invoice" group
     *   Lone fields                   → "Document Info" group
     */
    private Map<String, Map<String, Object>> groupSimpleFields(Map<String, Object> data) {
        Map<String, Object> simpleFields = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : data.entrySet()) {
            if (isSimple(entry.getValue())) {
                simpleFields.put(entry.getKey(), entry.getValue());
            }
        }

        // Count how many fields share each prefix
        Map<String, Integer> prefixCount = new LinkedHashMap<>();
        for (String key : simpleFields.keySet()) {
            prefixCount.merge(extractPrefix(key), 1, Integer::sum);
        }

        Map<String, Map<String, Object>> groups = new LinkedHashMap<>();
        Map<String, Object> ungrouped = new LinkedHashMap<>();

        for (Map.Entry<String, Object> entry : simpleFields.entrySet()) {
            String prefix = extractPrefix(entry.getKey());
            if (prefixCount.get(prefix) >= 2) {
                groups.computeIfAbsent(formatKey(prefix), k -> new LinkedHashMap<>())
                        .put(entry.getKey(), entry.getValue());
            } else {
                ungrouped.put(entry.getKey(), entry.getValue());
            }
        }

        if (!ungrouped.isEmpty()) {
            groups.put("Document Info", ungrouped);
        }

        log.debug("Grouped into {} sections: {}", groups.size(), groups.keySet());
        return groups;
    }

    /**
     * Extracts the camelCase prefix (first lowercase word) from a key.
     * "companyName" → "company", "invoiceNo" → "invoice", "grandTotal" → "grand"
     */
    private String extractPrefix(String key) {
        String[] parts = key.split("(?=[A-Z])");
        return parts[0].toLowerCase();
    }

    // ============================================================
    // Table Writers
    // ============================================================

    /**
     * Writes a key-value section table.
     *
     * Layout:
     *   ┌─ COMPANY INFO ─────────────┐
     *   │ Field Name    │ Value       │
     *   │ Company Name  │ TechSoft    │
     *   │ Company Email │ a@b.com     │
     *   └────────────────────────────┘
     */
    private int writeSectionTable(Sheet sheet, Styles s,
                                  String sectionName, Map<String, Object> fields,
                                  int rowIndex) {
        // Section title
        Row titleRow = sheet.createRow(rowIndex++);
        Cell titleCell = titleRow.createCell(0);
        titleCell.setCellValue(sectionName.toUpperCase());
        titleCell.setCellStyle(s.sectionTitle);
        sheet.addMergedRegion(new CellRangeAddress(
                rowIndex - 1, rowIndex - 1, 0, 1));

        // Field-Value rows
        for (Map.Entry<String, Object> entry : fields.entrySet()) {
            Row row = sheet.createRow(rowIndex++);

            Cell keyCell = row.createCell(0);
            keyCell.setCellValue(formatKey(entry.getKey()));
            keyCell.setCellStyle(s.keyCell);

            Cell valCell = row.createCell(1);
            valCell.setCellValue(entry.getValue() != null ? entry.getValue().toString() : "");
            valCell.setCellStyle(s.tableData);
        }

        return rowIndex;
    }

    /**
     * Writes a list field as a column table.
     *
     * Layout:
     *   ┌─ ITEMS ────────────────────────────┐
     *   │ Sr No │ Description │ Qty │ Price   │  ← header
     *   │ 1     │ Web Dev     │ 1   │ 50000   │  ← data (alternating colors)
     *   └────────────────────────────────────┘
     */
    private int writeListTable(Sheet sheet, Styles s,
                               String key, List<?> list,
                               int rowIndex) {
        // Section title
        Row titleRow = sheet.createRow(rowIndex++);
        Cell titleCell = titleRow.createCell(0);
        titleCell.setCellValue(formatKey(key).toUpperCase());
        titleCell.setCellStyle(s.sectionTitle);

        if (!(list.get(0) instanceof Map)) {
            // Flat list — single column
            for (Object item : list) {
                Row row = sheet.createRow(rowIndex++);
                Cell cell = row.createCell(0);
                cell.setCellValue(item != null ? item.toString() : "");
                cell.setCellStyle(s.tableData);
            }
            return rowIndex;
        }

        // Map-based list — column headers from first item keys
        Map<?, ?> firstItem = (Map<?, ?>) list.get(0);
        List<String> columns = new ArrayList<>(
                firstItem.keySet().stream().map(Object::toString).toList()
        );

        // Merge title across all columns
        if (columns.size() > 1) {
            sheet.addMergedRegion(new CellRangeAddress(
                    rowIndex - 1, rowIndex - 1, 0, columns.size() - 1));
        }

        // Column header row
        Row headerRow = sheet.createRow(rowIndex++);
        for (int col = 0; col < columns.size(); col++) {
            Cell cell = headerRow.createCell(col);
            cell.setCellValue(formatKey(columns.get(col)));
            cell.setCellStyle(s.tableHeader);
        }

        // Data rows with alternating colors
        int count = 0;
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> rowMap)) continue;

            Row dataRow = sheet.createRow(rowIndex++);
            CellStyle rowStyle = (count % 2 == 0) ? s.tableData : s.tableDataAlt;

            for (int col = 0; col < columns.size(); col++) {
                Object val = rowMap.get(columns.get(col));
                Cell cell = dataRow.createCell(col);
                cell.setCellValue(val != null ? val.toString() : "");
                cell.setCellStyle(rowStyle);
            }
            count++;
        }

        log.debug("List table '{}' — {} cols, {} rows", key, columns.size(), count);
        return rowIndex;
    }

    /**
     * Writes a nested Map as a key-value section table.
     */
    private int writeNestedMapTable(Sheet sheet, Styles s,
                                    String sectionName, Map<?, ?> map,
                                    int rowIndex) {
        Map<String, Object> fields = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            fields.put(entry.getKey().toString(), entry.getValue());
        }
        return writeSectionTable(sheet, s, sectionName, fields, rowIndex);
    }

    // ============================================================
    // Title Row
    // ============================================================

    private int writeTitle(Sheet sheet, Styles s, int rowIndex) {
        Row row = sheet.createRow(rowIndex);
        row.setHeightInPoints(32);
        Cell cell = row.createCell(0);
        cell.setCellValue("Generated Document");
        cell.setCellStyle(s.title);
        sheet.addMergedRegion(new CellRangeAddress(rowIndex, rowIndex, 0, 6));
        return rowIndex + 1;
    }

    // ============================================================
    // Helpers
    // ============================================================

    private boolean isSimple(Object value) {
        return !(value instanceof List) && !(value instanceof Map);
    }

    /**
     * Converts camelCase or underscore key to human-readable label.
     * "companyName" → "Company Name", "grand_total" → "Grand Total"
     */
    private String formatKey(String key) {
        String spaced = key
                .replaceAll("([A-Z])", " $1")
                .replaceAll("_", " ")
                .trim();
        if (spaced.isEmpty()) return key;
        return Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
    }

    // ============================================================
    // Cell Styles
    // ============================================================

    private static class Styles {
        final CellStyle title;
        final CellStyle sectionTitle;
        final CellStyle tableHeader;
        final CellStyle keyCell;
        final CellStyle tableData;
        final CellStyle tableDataAlt;

        Styles(Workbook wb) {
            this.title        = titleStyle(wb);
            this.sectionTitle = sectionTitleStyle(wb);
            this.tableHeader  = tableHeaderStyle(wb);
            this.keyCell      = keyCellStyle(wb);
            this.tableData    = dataStyle(wb, false);
            this.tableDataAlt = dataStyle(wb, true);
        }

        private CellStyle titleStyle(Workbook wb) {
            CellStyle s = wb.createCellStyle();
            Font f = wb.createFont();
            f.setBold(true);
            f.setFontHeightInPoints((short) 16);
            f.setColor(IndexedColors.WHITE.getIndex());
            s.setFont(f);
            s.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
            s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            s.setAlignment(HorizontalAlignment.CENTER);
            s.setVerticalAlignment(VerticalAlignment.CENTER);
            return s;
        }

        private CellStyle sectionTitleStyle(Workbook wb) {
            CellStyle s = wb.createCellStyle();
            Font f = wb.createFont();
            f.setBold(true);
            f.setFontHeightInPoints((short) 12);
            f.setColor(IndexedColors.WHITE.getIndex());
            s.setFont(f);
            s.setFillForegroundColor(IndexedColors.DARK_TEAL.getIndex());
            s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            s.setAlignment(HorizontalAlignment.LEFT);
            return s;
        }

        private CellStyle tableHeaderStyle(Workbook wb) {
            CellStyle s = wb.createCellStyle();
            Font f = wb.createFont();
            f.setBold(true);
            f.setColor(IndexedColors.WHITE.getIndex());
            s.setFont(f);
            s.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
            s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            s.setBorderBottom(BorderStyle.THIN);
            s.setBorderTop(BorderStyle.THIN);
            s.setBorderLeft(BorderStyle.THIN);
            s.setBorderRight(BorderStyle.THIN);
            s.setAlignment(HorizontalAlignment.CENTER);
            return s;
        }

        private CellStyle keyCellStyle(Workbook wb) {
            CellStyle s = wb.createCellStyle();
            Font f = wb.createFont();
            f.setBold(true);
            f.setColor(IndexedColors.DARK_BLUE.getIndex());
            s.setFont(f);
            s.setFillForegroundColor(IndexedColors.LIGHT_CORNFLOWER_BLUE.getIndex());
            s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            s.setBorderBottom(BorderStyle.THIN);
            s.setBorderTop(BorderStyle.THIN);
            s.setBorderLeft(BorderStyle.THIN);
            s.setBorderRight(BorderStyle.THIN);
            return s;
        }

        private CellStyle dataStyle(Workbook wb, boolean alt) {
            CellStyle s = wb.createCellStyle();
            if (alt) {
                s.setFillForegroundColor(IndexedColors.LIGHT_YELLOW.getIndex());
                s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            }
            s.setBorderBottom(BorderStyle.THIN);
            s.setBorderTop(BorderStyle.THIN);
            s.setBorderLeft(BorderStyle.THIN);
            s.setBorderRight(BorderStyle.THIN);
            return s;
        }
    }
}