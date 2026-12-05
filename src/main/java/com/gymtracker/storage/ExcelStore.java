package com.gymtracker.storage;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.OutputStream;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;

/** Writes the "Download backup" .xlsx workbook. */
@Component
public class ExcelStore {

    private final ReentrantLock lock = new ReentrantLock();

    /** Writes the workbook to a stream (left open). */
    public void write(OutputStream out, List<SheetData> sheets) throws IOException {
        lock.lock();
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            CellStyle headerStyle = wb.createCellStyle();
            Font bold = wb.createFont();
            bold.setBold(true);
            headerStyle.setFont(bold);
            headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            for (SheetData data : sheets) {
                Sheet sheet = wb.createSheet(data.name());
                int[] widths = new int[data.headers().size()];
                Row header = sheet.createRow(0);
                for (int c = 0; c < widths.length; c++) {
                    Cell cell = header.createCell(c);
                    cell.setCellValue(data.headers().get(c));
                    cell.setCellStyle(headerStyle);
                    widths[c] = data.headers().get(c).length();
                }
                int r = 1;
                for (List<Object> values : data.rows()) {
                    Row row = sheet.createRow(r++);
                    for (int c = 0; c < Math.min(values.size(), widths.length); c++) {
                        Object v = values.get(c);
                        Cell cell = row.createCell(c);
                        if (v instanceof Number n) {
                            cell.setCellValue(n.doubleValue());
                        } else if (v != null) {
                            cell.setCellValue(v.toString());
                        }
                        widths[c] = Math.max(widths[c], v == null ? 0 : v.toString().length());
                    }
                }
                for (int c = 0; c < widths.length; c++) {
                    sheet.setColumnWidth(c, Math.min(60, widths[c] + 3) * 256);
                }
                sheet.createFreezePane(0, 1);
            }

            wb.write(out);
        } finally {
            lock.unlock();
        }
    }
}
