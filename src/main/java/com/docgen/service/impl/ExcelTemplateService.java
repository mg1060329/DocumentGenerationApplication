package com.docgen.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.*;

/**
 * Fills {{placeholders}} in an existing .xlsx template with actual JSON data.
 *
 * Placeholder syntax:
 *   Simple field  → {{companyName}}, {{invoiceNo}}, {{grandTotal}}
 *   List field    → {{items.description}}, {{items.quantity}}, {{items.total}}
 *   Row number    → {{#}}  (auto row number per list item)
 *
 * Bugs fixed vs previous version:
 *   1. Merged cells now handled — master cell value is replaced correctly
 *   2. List row expansion fixed — template row snapshot taken BEFORE insert,
 *      no duplicate rows anymore
 *   3. Field name aliasing — if template has {{taxAmount}} but JSON has "tax",
 *      both are tried automatically
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExcelTemplateService {

    private final ObjectMapper objectMapper;

    private static final String PLACEHOLDER_START = "{{";
    private static final String PLACEHOLDER_END   = "}}";

    // ============================================
    // Main Entry Point
    // ============================================

    /**
     * @param templateBytes Raw bytes of .xlsx template file
     * @param dataJson      JSON string of document data
     * @return Filled .xlsx as byte[]
     */
    public byte[] generateFromTemplate(byte[] templateBytes, String dataJson) throws Exception {
        log.info("Starting template-based Excel generation, template size: {} bytes", templateBytes.length);

        Map<String, Object> data = objectMapper.readValue(
                dataJson, new TypeReference<>() {});

        log.debug("Parsed data contains {} top-level keys: {}", data.size(), data.keySet());

        try (ByteArrayInputStream bis = new ByteArrayInputStream(templateBytes);
             Workbook workbook = new XSSFWorkbook(bis)) {

            for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
                Sheet sheet = workbook.getSheetAt(i);
                log.debug("Processing sheet: {}", sheet.getSheetName());
                processSheet(sheet, data);
            }

            try (ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
                workbook.write(bos);
                log.info("Excel generated successfully — output size: {} bytes", bos.size());
                return bos.toByteArray();
            }
        }
    }

    // ============================================
    // Sheet Processing
    // ============================================

    private void processSheet(Sheet sheet, Map<String, Object> data) {
        // Step 1: Find list template rows (rows with {{listName.field}} placeholders)
        Map<Integer, String> listRows = findListRows(sheet);
        log.debug("Found {} list template rows: {}", listRows.size(), listRows);

        for (Map.Entry<Integer, String> entry : listRows.entrySet()) {
            int rowIndex = entry.getKey();
            String listName = entry.getValue();

            Object listValue = data.get(listName);
            if (!(listValue instanceof List<?> list) || list.isEmpty()) {
                log.warn("List '{}' is empty or not found — clearing template row", listName);
                clearRow(sheet.getRow(rowIndex));
                continue;
            }

            expandListRow(sheet, rowIndex, listName, list);
        }

        // Step 2: Replace all simple {{field}} placeholders across all cells
        replaceSimplePlaceholders(sheet, data);
    }

    // ============================================
    // List Row Detection
    // ============================================

    /**
     * Scans all rows to find list template rows.
     * A list row contains {{listName.fieldName}} pattern.
     * Returns: Map of rowIndex → listName
     */
    private Map<Integer, String> findListRows(Sheet sheet) {
        Map<Integer, String> result = new LinkedHashMap<>();

        for (Row row : sheet) {
            if (row == null) continue;
            for (Cell cell : row) {
                String val = getCellStringValue(cell);
                if (val.contains(PLACEHOLDER_START) && val.contains(".")) {
                    int start = val.indexOf(PLACEHOLDER_START) + 2;
                    int dot   = val.indexOf(".", start);
                    int end   = val.indexOf(PLACEHOLDER_END, dot);
                    if (dot > start && end > dot) {
                        String listName = val.substring(start, dot);
                        result.put(row.getRowNum(), listName);
                        break;
                    }
                }
            }
        }
        return result;
    }

    // ============================================
    // List Row Expansion
    // ============================================

    /**
     * Expands a single template row into N rows — one per list item.
     *
     * Key fix: snapshot template row BEFORE any modification or insertion,
     * then fill first item in original row, insert new rows for the rest.
     * This prevents duplicate rows that appeared in the previous version.
     */
    private void expandListRow(Sheet sheet, int rowIndex, String listName, List<?> listData) {
        log.debug("Expanding row {} for list '{}' with {} items", rowIndex, listName, listData.size());

        Row templateRow = sheet.getRow(rowIndex);
        if (templateRow == null) return;

        // ── Snapshot template row BEFORE any changes ──
        List<CellSnapshot> snapshot = snapshotRow(templateRow);

        // ── Fill first item into existing template row ──
        fillRowFromSnapshot(templateRow, snapshot, listName, listData.get(0), 0);

        // ── Insert new rows for remaining items ──
        if (listData.size() > 1) {
            sheet.shiftRows(rowIndex + 1, sheet.getLastRowNum(), listData.size() - 1);

            for (int i = 1; i < listData.size(); i++) {
                int newRowIdx = rowIndex + i;
                Row newRow = sheet.createRow(newRowIdx);
                newRow.setHeight(templateRow.getHeight());
                fillRowFromSnapshot(newRow, snapshot, listName, listData.get(i), i);
            }
        }
    }

    /**
     * Fills one row using a template snapshot + one list item's data.
     */
    private void fillRowFromSnapshot(Row targetRow, List<CellSnapshot> snapshot,
                                     String listName, Object item, int itemIndex) {
        if (!(item instanceof Map)) {
            log.warn("List item at index {} is not a Map — skipping", itemIndex);
            return;
        }

        @SuppressWarnings("unchecked")
        Map<String, Object> itemMap = (Map<String, Object>) item;

        for (CellSnapshot snap : snapshot) {
            Cell cell = targetRow.createCell(snap.colIndex);

            if (snap.style != null) {
                cell.setCellStyle(snap.style);
            }

            String val = snap.value;

            // Replace {{#}} with row number
            if (val.contains("{{#}}")) {
                val = val.replace("{{#}}", String.valueOf(itemIndex + 1));
            }

            // Replace {{listName.field}} with actual value
            if (val.contains(PLACEHOLDER_START) && val.contains(".")) {
                val = replaceListPlaceholders(val, listName, itemMap);
            }

            cell.setCellValue(val.isEmpty() ? null : val);
        }
    }

    // ============================================
    // Simple Placeholder Replacement
    // ============================================

    /**
     * Replaces all {{simpleField}} placeholders across the entire sheet.
     *
     * Key fix: Apache POI merged cells — only the master (top-left) cell
     * holds the value. Iterating all cells and calling getCellStringValue()
     * correctly reads master cell values, so merged cells are handled properly.
     */
    private void replaceSimplePlaceholders(Sheet sheet, Map<String, Object> data) {
        Map<String, String> flatData = buildFlatData(data);

        for (Row row : sheet) {
            if (row == null) continue;
            for (Cell cell : row) {
                if (cell == null) continue;
                String val = getCellStringValue(cell);
                if (val.isEmpty() || !val.contains(PLACEHOLDER_START)) continue;

                String replaced = val;
                for (Map.Entry<String, String> entry : flatData.entrySet()) {
                    String placeholder = PLACEHOLDER_START + entry.getKey() + PLACEHOLDER_END;
                    if (replaced.contains(placeholder)) {
                        replaced = replaced.replace(placeholder, entry.getValue());
                    }
                }

                if (!replaced.equals(val)) {
                    cell.setCellValue(replaced);
                    log.debug("Replaced [{}]: '{}' → '{}'", cell.getAddress(), val, replaced);
                }
            }
        }
    }

    // ============================================
    // Helpers
    // ============================================

    /**
     * Builds a flat String map from data.
     *
     * Also handles field name aliasing:
     *   JSON "tax" → also registered as "taxAmount" so {{taxAmount}} in template works
     *   JSON "taxAmount" → also registered as "tax"
     *
     * Add more aliases here as needed for your document types.
     */
    private Map<String, String> buildFlatData(Map<String, Object> data) {
        Map<String, String> flat = new LinkedHashMap<>();

        for (Map.Entry<String, Object> entry : data.entrySet()) {
            if (entry.getValue() instanceof List || entry.getValue() instanceof Map) continue;

            String key = entry.getKey();
            String val = entry.getValue() != null ? entry.getValue().toString() : "";
            flat.put(key, val);

            // Field name aliases — add more as needed
            if (key.equals("tax"))        flat.putIfAbsent("taxAmount", val);
            if (key.equals("taxAmount"))  flat.putIfAbsent("tax", val);
            if (key.equals("gst"))        flat.putIfAbsent("taxAmount", val);
        }

        return flat;
    }

    private String replaceListPlaceholders(String val, String listName, Map<String, Object> itemMap) {
        String result = val;
        for (Map.Entry<String, Object> entry : itemMap.entrySet()) {
            String placeholder = PLACEHOLDER_START + listName + "." + entry.getKey() + PLACEHOLDER_END;
            if (result.contains(placeholder)) {
                result = result.replace(
                        placeholder,
                        entry.getValue() != null ? entry.getValue().toString() : ""
                );
            }
        }
        return result;
    }

    private String getCellStringValue(Cell cell) {
        if (cell == null) return "";
        if (cell.getCellType() == CellType.STRING) {
            String val = cell.getStringCellValue();
            return val != null ? val : "";
        }
        return "";
    }

    private void clearRow(Row row) {
        if (row == null) return;
        for (Cell cell : row) {
            if (cell != null) cell.setBlank();
        }
    }

    // ============================================
    // Cell Snapshot — captures template row before modification
    // ============================================

    private List<CellSnapshot> snapshotRow(Row row) {
        List<CellSnapshot> snapshots = new ArrayList<>();
        for (Cell cell : row) {
            CellSnapshot snap = new CellSnapshot();
            snap.colIndex = cell.getColumnIndex();
            snap.value    = getCellStringValue(cell);
            snap.style    = cell.getCellStyle();
            snapshots.add(snap);
        }
        return snapshots;
    }

    private static class CellSnapshot {
        int colIndex;
        String value;
        CellStyle style;
    }
}