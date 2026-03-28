package com.docgen.util;

import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.*;

import java.io.ByteArrayOutputStream;

/**
 * Utility class that programmatically creates pre-built .xlsx template files.
 *
 * These templates are created ONCE at startup via DataInitializer and stored
 * as binary (BYTEA) in the templates table in the database.
 *
 * Each template uses {{placeholder}} syntax for dynamic fields.
 * The ExcelTemplateService reads these templates and fills placeholders at generation time.
 *
 * Templates created:
 * 1. Fee Receipt   — Receipt header, student info, fee table, total
 * 2. Attendance    — Institution header, class info, student attendance table
 * 3. Invoice       — Company header, client info, line items table, totals
 */
@Slf4j
public class ExcelTemplateBuilder {

    // ============================================
    // Color Constants
    // ============================================
    private static final XSSFColor DARK_BLUE    = rgb(31,  73,  125);
    private static final XSSFColor LIGHT_BLUE   = rgb(189, 215, 238);
    private static final XSSFColor DARK_GREEN   = rgb(55,  86,  35);
    private static final XSSFColor LIGHT_GREEN  = rgb(226, 239, 218);
    private static final XSSFColor DARK_RED     = rgb(192, 0,   0);
    private static final XSSFColor LIGHT_RED    = rgb(255, 204, 204);
    private static final XSSFColor DARK_GREY    = rgb(89,  89,  89);
    private static final XSSFColor LIGHT_GREY   = rgb(242, 242, 242);
    private static final XSSFColor WHITE        = rgb(255, 255, 255);
    private static final XSSFColor YELLOW       = rgb(255, 255, 153);
    private static final XSSFColor DARK_ORANGE  = rgb(197, 90,  17);
    private static final XSSFColor LIGHT_ORANGE = rgb(252, 228, 214);

    // ============================================
    // PUBLIC BUILDERS
    // ============================================

    /**
     * Creates a Fee Receipt .xlsx template.
     *
     * Placeholders used:
     * Simple  : {{institutionName}}, {{institutionAddress}}, {{institutionContact}},
     *           {{receiptNo}}, {{receiptDate}}, {{studentName}}, {{studentId}},
     *           {{className}}, {{academicYear}}, {{paymentMode}}, {{paymentStatus}}, {{totalAmount}}
     * List    : {{feeItems.description}}, {{feeItems.amount}}  (row repeated per fee item)
     *
     * @return .xlsx template as byte array
     */
    public static byte[] buildFeeReceiptTemplate() throws Exception {
        log.info("Building Fee Receipt Excel template");
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet("Fee Receipt");

            // Set column widths
            sheet.setColumnWidth(0, 1500);   // # column
            sheet.setColumnWidth(1, 7000);   // Label / Description column
            sheet.setColumnWidth(2, 12000);  // Value / Amount column

            int r = 0;

            // Row 0: Institution name (large header)
            r = addMergedRow(wb, sheet, r, "{{institutionName}}", 3,
                    18, true, DARK_BLUE, WHITE, HorizontalAlignment.CENTER, 700);

            // Row 1: Address
            r = addMergedRow(wb, sheet, r, "{{institutionAddress}}", 3,
                    10, false, LIGHT_BLUE, DARK_BLUE, HorizontalAlignment.CENTER, 350);

            // Row 2: Contact
            r = addMergedRow(wb, sheet, r, "{{institutionContact}}", 3,
                    10, false, LIGHT_BLUE, DARK_BLUE, HorizontalAlignment.CENTER, 350);

            // Row 3: Empty separator
            sheet.createRow(r++).setHeightInPoints(8);

            // Row 4: "FEE RECEIPT" title
            r = addMergedRow(wb, sheet, r, "FEE RECEIPT", 3,
                    14, true, DARK_GREY, WHITE, HorizontalAlignment.CENTER, 500);

            // Row 5: Empty separator
            sheet.createRow(r++).setHeightInPoints(8);

            // Rows 6-13: Receipt details (label | value)
            r = addLabelValue(wb, sheet, r, "Receipt No.",   "{{receiptNo}}");
            r = addLabelValue(wb, sheet, r, "Receipt Date",  "{{receiptDate}}");
            r = addLabelValue(wb, sheet, r, "Student Name",  "{{studentName}}");
            r = addLabelValue(wb, sheet, r, "Student ID",    "{{studentId}}");
            r = addLabelValue(wb, sheet, r, "Class / Course","{{className}}");
            r = addLabelValue(wb, sheet, r, "Academic Year", "{{academicYear}}");
            r = addLabelValue(wb, sheet, r, "Payment Mode",  "{{paymentMode}}");
            r = addLabelValue(wb, sheet, r, "Payment Status","{{paymentStatus}}");

            // Empty separator
            sheet.createRow(r++).setHeightInPoints(8);

            // Fee Details section header
            r = addMergedRow(wb, sheet, r, "FEE DETAILS", 3,
                    11, true, DARK_GREY, WHITE, HorizontalAlignment.LEFT, 400);

            // Fee table header row
            XSSFRow feeHeader = sheet.createRow(r++);
            addHeaderCell(wb, feeHeader, 0, "#",               DARK_BLUE, WHITE);
            addHeaderCell(wb, feeHeader, 1, "Fee Description", DARK_BLUE, WHITE);
            addHeaderCell(wb, feeHeader, 2, "Amount",          DARK_BLUE, WHITE);

            // Fee items template row (will be repeated per item by ExcelTemplateService)
            XSSFRow feeItemRow = sheet.createRow(r++);
            addDataCell(wb, feeItemRow, 0, "{{#}}",                      LIGHT_GREY, HorizontalAlignment.CENTER);
            addDataCell(wb, feeItemRow, 1, "{{feeItems.description}}",   WHITE,      HorizontalAlignment.LEFT);
            addDataCell(wb, feeItemRow, 2, "{{feeItems.amount}}",        WHITE,      HorizontalAlignment.RIGHT);

            // Empty separator
            sheet.createRow(r++).setHeightInPoints(8);

            // Total row (highlighted)
            XSSFRow totalRow = sheet.createRow(r++);
            totalRow.setHeightInPoints(22);
            XSSFCell totalLabelCell = totalRow.createCell(1);
            totalLabelCell.setCellValue("TOTAL AMOUNT");
            totalLabelCell.setCellStyle(createStyle(wb, 12, true, YELLOW, DARK_GREY,
                    HorizontalAlignment.RIGHT, true));
            XSSFCell totalValueCell = totalRow.createCell(2);
            totalValueCell.setCellValue("{{totalAmount}}");
            totalValueCell.setCellStyle(createStyle(wb, 12, true, YELLOW, DARK_GREY,
                    HorizontalAlignment.RIGHT, true));

            // Footer note
            sheet.createRow(r++).setHeightInPoints(8);
            r = addMergedRow(wb, sheet, r,
                    "This is a computer generated receipt. No signature required.", 3,
                    9, false, WHITE, DARK_GREY, HorizontalAlignment.CENTER, 300);

            return toBytes(wb);
        }
    }

    /**
     * Creates an Attendance Sheet .xlsx template.
     *
     * Placeholders used:
     * Simple : {{institutionName}}, {{monthYear}}, {{className}},
     *          {{subjectName}}, {{teacherName}}, {{totalClasses}}, {{generatedDate}}
     * List   : {{students.studentId}}, {{students.studentName}},
     *          {{students.presentDays}}, {{students.absentDays}}, {{students.percentage}}
     *
     * @return .xlsx template as byte array
     */
    public static byte[] buildAttendanceTemplate() throws Exception {
        log.info("Building Attendance Sheet Excel template");
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet("Attendance Sheet");

            // Column widths
            sheet.setColumnWidth(0, 1200);   // #
            sheet.setColumnWidth(1, 4000);   // Student ID
            sheet.setColumnWidth(2, 8000);   // Student Name
            sheet.setColumnWidth(3, 3500);   // Present
            sheet.setColumnWidth(4, 3500);   // Absent
            sheet.setColumnWidth(5, 4000);   // Percentage
            sheet.setColumnWidth(6, 4000);   // Status

            int r = 0;

            // Institution header
            r = addMergedRow(wb, sheet, r, "{{institutionName}}", 7,
                    18, true, DARK_GREEN, WHITE, HorizontalAlignment.CENTER, 700);

            // Attendance report title
            r = addMergedRow(wb, sheet, r, "ATTENDANCE REPORT — {{monthYear}}", 7,
                    12, true, LIGHT_GREEN, DARK_GREEN, HorizontalAlignment.CENTER, 450);

            // Empty separator
            sheet.createRow(r++).setHeightInPoints(8);

            // Meta info row 1: Class | Subject
            XSSFRow meta1 = sheet.createRow(r++);
            meta1.setHeightInPoints(20);
            addLabelValueInline(wb, meta1, 0, "Class:",   "{{className}}",   LIGHT_GREY);
            addLabelValueInline(wb, meta1, 3, "Subject:", "{{subjectName}}", LIGHT_GREY);

            // Meta info row 2: Teacher | Total Classes
            XSSFRow meta2 = sheet.createRow(r++);
            meta2.setHeightInPoints(20);
            addLabelValueInline(wb, meta2, 0, "Teacher:",        "{{teacherName}}",  LIGHT_GREY);
            addLabelValueInline(wb, meta2, 3, "Total Classes:",  "{{totalClasses}}", LIGHT_GREY);

            // Empty separator
            sheet.createRow(r++).setHeightInPoints(8);

            // Table header
            XSSFRow tableHeader = sheet.createRow(r++);
            tableHeader.setHeightInPoints(22);
            addHeaderCell(wb, tableHeader, 0, "#",            DARK_GREEN, WHITE);
            addHeaderCell(wb, tableHeader, 1, "Student ID",   DARK_GREEN, WHITE);
            addHeaderCell(wb, tableHeader, 2, "Student Name", DARK_GREEN, WHITE);
            addHeaderCell(wb, tableHeader, 3, "Present",      DARK_GREEN, WHITE);
            addHeaderCell(wb, tableHeader, 4, "Absent",       DARK_GREEN, WHITE);
            addHeaderCell(wb, tableHeader, 5, "Percentage",   DARK_GREEN, WHITE);
            addHeaderCell(wb, tableHeader, 6, "Status",       DARK_GREEN, WHITE);

            // Student data template row (repeated per student by ExcelTemplateService)
            XSSFRow studentRow = sheet.createRow(r++);
            studentRow.setHeightInPoints(18);
            addDataCell(wb, studentRow, 0, "{{#}}",                          WHITE, HorizontalAlignment.CENTER);
            addDataCell(wb, studentRow, 1, "{{students.studentId}}",         WHITE, HorizontalAlignment.CENTER);
            addDataCell(wb, studentRow, 2, "{{students.studentName}}",       WHITE, HorizontalAlignment.LEFT);
            addDataCell(wb, studentRow, 3, "{{students.presentDays}}",       WHITE, HorizontalAlignment.CENTER);
            addDataCell(wb, studentRow, 4, "{{students.absentDays}}",        WHITE, HorizontalAlignment.CENTER);
            addDataCell(wb, studentRow, 5, "{{students.percentage}}",        WHITE, HorizontalAlignment.CENTER);
            addDataCell(wb, studentRow, 6, "{{students.status}}",            WHITE, HorizontalAlignment.CENTER);

            // Footer
            sheet.createRow(r++).setHeightInPoints(8);
            r = addMergedRow(wb, sheet, r, "Generated on: {{generatedDate}}", 7,
                    9, false, WHITE, DARK_GREY, HorizontalAlignment.RIGHT, 300);

            return toBytes(wb);
        }
    }

    /**
     * Creates an Invoice .xlsx template.
     *
     * Placeholders used:
     * Simple : {{companyName}}, {{companyAddress}}, {{companyEmail}}, {{companyPhone}},
     *          {{invoiceNo}}, {{invoiceDate}}, {{dueDate}},
     *          {{clientName}}, {{clientAddress}}, {{clientEmail}},
     *          {{subtotal}}, {{tax}}, {{discount}}, {{grandTotal}}, {{notes}}
     * List   : {{items.description}}, {{items.quantity}}, {{items.unitPrice}}, {{items.total}}
     *
     * @return .xlsx template as byte array
     */
    public static byte[] buildInvoiceTemplate() throws Exception {
        log.info("Building Invoice Excel template");
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet("Invoice");

            // Column widths
            sheet.setColumnWidth(0, 1200);   // #
            sheet.setColumnWidth(1, 12000);  // Description
            sheet.setColumnWidth(2, 3500);   // Qty
            sheet.setColumnWidth(3, 5000);   // Unit Price
            sheet.setColumnWidth(4, 5000);   // Total

            int r = 0;

            // Company header
            r = addMergedRow(wb, sheet, r, "{{companyName}}", 5,
                    18, true, DARK_ORANGE, WHITE, HorizontalAlignment.LEFT, 700);
            r = addMergedRow(wb, sheet, r, "{{companyAddress}}", 5,
                    10, false, LIGHT_ORANGE, DARK_ORANGE, HorizontalAlignment.LEFT, 350);
            r = addMergedRow(wb, sheet, r, "Email: {{companyEmail}}  |  Phone: {{companyPhone}}", 5,
                    10, false, LIGHT_ORANGE, DARK_ORANGE, HorizontalAlignment.LEFT, 350);

            // Empty separator
            sheet.createRow(r++).setHeightInPoints(8);

            // Invoice meta info
            r = addMergedRow(wb, sheet, r, "INVOICE", 5,
                    16, true, DARK_GREY, WHITE, HorizontalAlignment.RIGHT, 550);

            XSSFRow invoiceMeta1 = sheet.createRow(r++);
            addLabelValueInline(wb, invoiceMeta1, 3, "Invoice No:", "{{invoiceNo}}", LIGHT_GREY);

            XSSFRow invoiceMeta2 = sheet.createRow(r++);
            addLabelValueInline(wb, invoiceMeta2, 3, "Date:",       "{{invoiceDate}}", LIGHT_GREY);

            XSSFRow invoiceMeta3 = sheet.createRow(r++);
            addLabelValueInline(wb, invoiceMeta3, 3, "Due Date:",   "{{dueDate}}", LIGHT_RED);

            // Empty separator
            sheet.createRow(r++).setHeightInPoints(8);

            // Bill To section
            r = addMergedRow(wb, sheet, r, "BILL TO", 5,
                    11, true, DARK_GREY, WHITE, HorizontalAlignment.LEFT, 380);
            r = addMergedRow(wb, sheet, r, "{{clientName}}", 5,
                    12, true, LIGHT_GREY, DARK_GREY, HorizontalAlignment.LEFT, 400);
            r = addMergedRow(wb, sheet, r, "{{clientAddress}}", 5,
                    10, false, LIGHT_GREY, DARK_GREY, HorizontalAlignment.LEFT, 350);
            r = addMergedRow(wb, sheet, r, "{{clientEmail}}", 5,
                    10, false, LIGHT_GREY, DARK_GREY, HorizontalAlignment.LEFT, 350);

            // Empty separator
            sheet.createRow(r++).setHeightInPoints(8);

            // Items table header
            XSSFRow itemsHeader = sheet.createRow(r++);
            itemsHeader.setHeightInPoints(22);
            addHeaderCell(wb, itemsHeader, 0, "#",           DARK_ORANGE, WHITE);
            addHeaderCell(wb, itemsHeader, 1, "Description", DARK_ORANGE, WHITE);
            addHeaderCell(wb, itemsHeader, 2, "Qty",         DARK_ORANGE, WHITE);
            addHeaderCell(wb, itemsHeader, 3, "Unit Price",  DARK_ORANGE, WHITE);
            addHeaderCell(wb, itemsHeader, 4, "Total",       DARK_ORANGE, WHITE);

            // Items template row (repeated per item)
            XSSFRow itemRow = sheet.createRow(r++);
            itemRow.setHeightInPoints(18);
            addDataCell(wb, itemRow, 0, "{{#}}",                    WHITE, HorizontalAlignment.CENTER);
            addDataCell(wb, itemRow, 1, "{{items.description}}",    WHITE, HorizontalAlignment.LEFT);
            addDataCell(wb, itemRow, 2, "{{items.quantity}}",       WHITE, HorizontalAlignment.CENTER);
            addDataCell(wb, itemRow, 3, "{{items.unitPrice}}",      WHITE, HorizontalAlignment.RIGHT);
            addDataCell(wb, itemRow, 4, "{{items.total}}",          WHITE, HorizontalAlignment.RIGHT);

            // Empty separator
            sheet.createRow(r++).setHeightInPoints(8);

            // Totals section
            r = addTotalRow(wb, sheet, r, "Subtotal:",   "{{subtotal}}",   WHITE);
            r = addTotalRow(wb, sheet, r, "Tax (18%):",  "{{tax}}",        WHITE);
            r = addTotalRow(wb, sheet, r, "Discount:",   "{{discount}}",   WHITE);
            r = addTotalRow(wb, sheet, r, "GRAND TOTAL:","{{grandTotal}}", YELLOW);

            // Notes
            sheet.createRow(r++).setHeightInPoints(8);
            r = addMergedRow(wb, sheet, r, "Notes:", 5,
                    10, true, LIGHT_GREY, DARK_GREY, HorizontalAlignment.LEFT, 350);
            r = addMergedRow(wb, sheet, r, "{{notes}}", 5,
                    10, false, WHITE, DARK_GREY, HorizontalAlignment.LEFT, 350);

            return toBytes(wb);
        }
    }

    // ============================================
    // Cell / Row Building Helpers
    // ============================================

    /** Adds a merged row spanning given columns with styled text. */
    private static int addMergedRow(XSSFWorkbook wb, XSSFSheet sheet, int rowIndex,
                                     String text, int colSpan, int fontSize, boolean bold,
                                     XSSFColor bgColor, XSSFColor fontColor,
                                     HorizontalAlignment align, int heightInTwips) {
        XSSFRow row = sheet.createRow(rowIndex);
        row.setHeight((short) heightInTwips);
        XSSFCell cell = row.createCell(0);
        cell.setCellValue(text);
        cell.setCellStyle(createStyle(wb, fontSize, bold, bgColor, fontColor, align, true));

        if (colSpan > 1) {
            sheet.addMergedRegion(new CellRangeAddress(rowIndex, rowIndex, 0, colSpan - 1));
            // Fill merged cells with same style (required for full background color)
            for (int c = 1; c < colSpan; c++) {
                XSSFCell mergedCell = row.createCell(c);
                mergedCell.setCellStyle(createStyle(wb, fontSize, bold, bgColor, fontColor, align, true));
            }
        }
        return rowIndex + 1;
    }

    /** Adds a label (col 0) + value (col 1) row with styled cells. */
    private static int addLabelValue(XSSFWorkbook wb, XSSFSheet sheet,
                                      int rowIndex, String label, String value) {
        XSSFRow row = sheet.createRow(rowIndex);
        row.setHeightInPoints(18);

        XSSFCell labelCell = row.createCell(0);
        labelCell.setCellValue(label);
        labelCell.setCellStyle(createStyle(wb, 10, true, LIGHT_GREY, DARK_GREY,
                HorizontalAlignment.LEFT, true));

        XSSFCell valueCell = row.createCell(1);
        valueCell.setCellValue(value);
        valueCell.setCellStyle(createStyle(wb, 10, false, WHITE, DARK_GREY,
                HorizontalAlignment.LEFT, true));

        // Empty third cell for border consistency
        XSSFCell emptyCell = row.createCell(2);
        emptyCell.setCellStyle(createStyle(wb, 10, false, WHITE, DARK_GREY,
                HorizontalAlignment.LEFT, true));

        return rowIndex + 1;
    }

    /** Adds inline label+value in specific columns of an existing row. */
    private static void addLabelValueInline(XSSFWorkbook wb, XSSFRow row,
                                             int startCol, String label, String value,
                                             XSSFColor bgColor) {
        XSSFCell labelCell = row.createCell(startCol);
        labelCell.setCellValue(label);
        labelCell.setCellStyle(createStyle(wb, 10, true, bgColor, DARK_GREY,
                HorizontalAlignment.LEFT, true));

        XSSFCell valueCell = row.createCell(startCol + 1);
        valueCell.setCellValue(value);
        valueCell.setCellStyle(createStyle(wb, 10, false, WHITE, DARK_GREY,
                HorizontalAlignment.LEFT, true));
    }

    /** Adds a header cell with bold white text on colored background. */
    private static void addHeaderCell(XSSFWorkbook wb, XSSFRow row, int col,
                                       String text, XSSFColor bgColor, XSSFColor fontColor) {
        XSSFCell cell = row.createCell(col);
        cell.setCellValue(text);
        cell.setCellStyle(createStyle(wb, 10, true, bgColor, fontColor,
                HorizontalAlignment.CENTER, true));
    }

    /** Adds a data cell with light background and border. */
    private static void addDataCell(XSSFWorkbook wb, XSSFRow row, int col,
                                     String text, XSSFColor bgColor, HorizontalAlignment align) {
        XSSFCell cell = row.createCell(col);
        cell.setCellValue(text);
        cell.setCellStyle(createStyle(wb, 10, false, bgColor, DARK_GREY, align, true));
    }

    /** Adds a totals row (label in col 3, value in col 4) for invoice. */
    private static int addTotalRow(XSSFWorkbook wb, XSSFSheet sheet, int rowIndex,
                                    String label, String value, XSSFColor bgColor) {
        XSSFRow row = sheet.createRow(rowIndex);
        row.setHeightInPoints(20);

        XSSFCell labelCell = row.createCell(3);
        labelCell.setCellValue(label);
        labelCell.setCellStyle(createStyle(wb, 10, true, bgColor, DARK_GREY,
                HorizontalAlignment.RIGHT, true));

        XSSFCell valueCell = row.createCell(4);
        valueCell.setCellValue(value);
        valueCell.setCellStyle(createStyle(wb, 10, true, bgColor, DARK_GREY,
                HorizontalAlignment.RIGHT, true));

        return rowIndex + 1;
    }

    // ============================================
    // Style Factory
    // ============================================

    /** Creates a fully configured XSSFCellStyle. */
    private static XSSFCellStyle createStyle(XSSFWorkbook wb, int fontSize, boolean bold,
                                              XSSFColor bgColor, XSSFColor fontColor,
                                              HorizontalAlignment align, boolean borders) {
        XSSFCellStyle style = wb.createCellStyle();

        // Font
        XSSFFont font = wb.createFont();
        font.setFontHeightInPoints((short) fontSize);
        font.setBold(bold);
        if (fontColor != null) font.setColor(fontColor);
        style.setFont(font);

        // Background
        if (bgColor != null) {
            style.setFillForegroundColor(bgColor);
            style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        }

        // Alignment
        style.setAlignment(align);
        style.setVerticalAlignment(VerticalAlignment.CENTER);

        // Borders
        if (borders) {
            style.setBorderTop(BorderStyle.THIN);
            style.setBorderBottom(BorderStyle.THIN);
            style.setBorderLeft(BorderStyle.THIN);
            style.setBorderRight(BorderStyle.THIN);
        }

        // Wrap text for long content
        style.setWrapText(true);

        return style;
    }

    // ============================================
    // Utilities
    // ============================================

    /** Creates XSSFColor from RGB values. */
    private static XSSFColor rgb(int r, int g, int b) {
        return new XSSFColor(new byte[]{(byte) r, (byte) g, (byte) b}, null);
    }

    /** Serializes workbook to byte array. */
    private static byte[] toBytes(XSSFWorkbook wb) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        wb.write(out);
        return out.toByteArray();
    }
}
