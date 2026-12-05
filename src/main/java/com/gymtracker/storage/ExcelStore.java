package com.gymtracker.storage;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Reads and writes .xlsx workbooks: used to import the files of the earlier Excel-based
 * version and to produce the "Download backup" workbook.
 */
@Component
public class ExcelStore {

    private final ReentrantLock lock = new ReentrantLock();

    /** Returns sheet name -> data rows (header row skipped), every cell as text. */
    public Map<String, List<List<String>>> read(Path file) {
        lock.lock();
        try (InputStream in = Files.newInputStream(file); Workbook wb = new XSSFWorkbook(in)) {
            DataFormatter fmt = new DataFormatter();
            Map<String, List<List<String>>> out = new LinkedHashMap<>();
            for (Sheet sheet : wb) {
                List<List<String>> rows = new ArrayList<>();
                Row header = sheet.getRow(0);
                int width = header == null ? 0 : Math.max(0, header.getLastCellNum());
                for (int r = 1; r <= sheet.getLastRowNum(); r++) {
                    Row row = sheet.getRow(r);
                    if (row == null) continue;
                    List<String> values = new ArrayList<>(width);
                    boolean any = false;
                    for (int c = 0; c < width; c++) {
                        String v = text(row.getCell(c), fmt);
                        any |= !v.isEmpty();
                        values.add(v);
                    }
                    if (any) rows.add(values);
                }
                out.put(sheet.getSheetName(), rows);
            }
            return out;
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + file, e);
        } finally {
            lock.unlock();
        }
    }

    /** Writes the workbook to a file (via a temp file and an atomic move). */
    public void write(Path file, List<SheetData> sheets) {
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            try (OutputStream out = Files.newOutputStream(tmp)) {
                write(out, sheets);
            }
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write " + file, e);
        }
    }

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

    private static String text(Cell cell, DataFormatter fmt) {
        if (cell == null) return "";
        // Dates typed directly in Excel come back as ISO yyyy-MM-dd.
        if (cell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
            return cell.getLocalDateTimeCellValue().toLocalDate().toString();
        }
        return fmt.formatCellValue(cell).trim();
    }
}
