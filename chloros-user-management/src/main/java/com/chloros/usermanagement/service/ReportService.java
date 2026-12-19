package com.chloros.usermanagement.service;

import com.chloros.usermanagement.model.LogData;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.util.List;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

@Service
public class ReportService {

    private static final String[] HEADERS = {"Date", "Client", "Analysis", "Elements", "Other Info"};

    public byte[] logsExcel(String sheetName, List<LogData> logs) {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet(sheetName);
            CellStyle headerStyle = workbook.createCellStyle();
            org.apache.poi.ss.usermodel.Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.GREEN.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setWrapText(true);

            Row header = sheet.createRow(0);
            for (int i = 0; i < HEADERS.length; i++) {
                Cell cell = header.createCell(i);
                cell.setCellValue(HEADERS[i]);
                cell.setCellStyle(headerStyle);
            }
            int rowIdx = 1;
            for (LogData log : logs) {
                Row row = sheet.createRow(rowIdx++);
                row.createCell(0).setCellValue(nvl(log.getDate()));
                row.createCell(1).setCellValue(nvl(log.getCustomerName()));
                row.createCell(2).setCellValue(nvl(log.getAnalysisName()));
                row.createCell(3).setCellValue(nvl(log.getElements()));
                row.createCell(4).setCellValue(nvl(log.getOtherInfo()));
            }
            sheet.setColumnWidth(0, 15 * 256);
            sheet.setColumnWidth(1, 20 * 256);
            sheet.setColumnWidth(2, 40 * 256);
            sheet.setColumnWidth(3, 25 * 256);
            sheet.setColumnWidth(4, 40 * 256);
            sheet.createFreezePane(0, 1);
            workbook.write(out);
            return out.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Could not build Excel report", ex);
        }
    }

    public byte[] logsPdf(String title, String subtitle, List<LogData> logs) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.LETTER.rotate(), 20, 20, 20, 20);
            PdfWriter.getInstance(document, out);
            document.open();
            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16);
            document.add(new Paragraph(title, titleFont));
            document.add(new Paragraph(subtitle));
            document.add(new Paragraph(" "));

            PdfPTable table = new PdfPTable(5);
            table.setWidthPercentage(100);
            table.setWidths(new float[] {12, 16, 24, 24, 24});
            Font headerFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, Color.WHITE);
            for (String header : HEADERS) {
                PdfPCell cell = new PdfPCell(new Phrase(header, headerFont));
                cell.setBackgroundColor(new Color(40, 167, 69));
                cell.setHorizontalAlignment(Element.ALIGN_CENTER);
                table.addCell(cell);
            }
            Font body = FontFactory.getFont(FontFactory.HELVETICA, 8);
            for (LogData log : logs) {
                table.addCell(new Phrase(nvl(log.getDate()), body));
                table.addCell(new Phrase(nvl(log.getCustomerName()), body));
                table.addCell(new Phrase(nvl(log.getAnalysisName()), body));
                table.addCell(new Phrase(nvl(log.getElements()), body));
                table.addCell(new Phrase(nvl(log.getOtherInfo()), body));
            }
            document.add(table);
            document.close();
            return out.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Could not build PDF report", ex);
        }
    }

    private String nvl(String value) {
        return value == null ? "" : value;
    }
}
