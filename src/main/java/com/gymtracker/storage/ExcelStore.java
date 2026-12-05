package com.gymtracker.storage;

import java.io.IOException;
import java.io.OutputStream;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

/** Writes the "Download backup" .xlsx workbook. */
@Component
public class ExcelStore {

    private final ReentrantLock lock = new ReentrantLock();

    /** Writes the workbook to a stream (left open). */
    public void write(OutputStream out, List<SheetData> sheets) throws IOException {
        lock.lock();
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            CellStyle headerStyle = workbook.createCellStyle();
            Font bold = workbook.createFont();
            bold.setBold(true);
            headerStyle.setFont(bold);
            headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            for (SheetData data : sheets) {
                Sheet sheet = workbook.createSheet(data.name());
                int[] widths = new int[data.headers().size()];
                Row header = sheet.createRow(0);
                for (int column = 0; column < widths.length; column++) {
                    Cell cell = header.createCell(column);
                    cell.setCellValue(data.headers().get(column));
                    cell.setCellStyle(headerStyle);
                    widths[column] = data.headers().get(column).length();
                }
                int rowIndex = 1;
                for (List<Object> values : data.rows()) {
                    Row row = sheet.createRow(rowIndex++);
                    for (int column = 0; column < Math.min(values.size(), widths.length); column++) {
                        Object value = values.get(column);
                        Cell cell = row.createCell(column);
                        if (value instanceof Number number) {
                            cell.setCellValue(number.doubleValue());
                        } else if (value != null) {
                            cell.setCellValue(value.toString());
                        }
                        widths[column] = Math.max(
                                widths[column],
                                value == null ? 0 : value.toString().length());
                    }
                }
                for (int column = 0; column < widths.length; column++) {
                    sheet.setColumnWidth(column, Math.min(60, widths[column] + 3) * 256);
                }
                sheet.createFreezePane(0, 1);
            }

            workbook.write(out);
        } finally {
            lock.unlock();
        }
    }
}
