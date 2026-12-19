package com.chloros.usermanagement.web;

import com.chloros.usermanagement.model.LogData;
import com.chloros.usermanagement.model.LogFolder;
import com.chloros.usermanagement.repository.LogDataRepository;
import com.chloros.usermanagement.repository.LogFolderRepository;
import com.chloros.usermanagement.service.MailService;
import com.chloros.usermanagement.service.ReportService;
import com.chloros.usermanagement.service.SpreadsheetImportService;
import jakarta.servlet.http.HttpSession;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class LogController {

    private final LogFolderRepository folders;
    private final LogDataRepository logs;
    private final SpreadsheetImportService importer;
    private final ReportService reports;
    private final MailService mailService;

    public LogController(
            LogFolderRepository folders,
            LogDataRepository logs,
            SpreadsheetImportService importer,
            ReportService reports,
            MailService mailService) {
        this.folders = folders;
        this.logs = logs;
        this.importer = importer;
        this.reports = reports;
        this.mailService = mailService;
    }

    @GetMapping("/logs")
    public String logs(
            @RequestParam(name = "folder_id", required = false) Long folderId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(name = "per_page", defaultValue = "50") int perPage,
            Model model) {
        page = Math.max(page, 1);
        perPage = Math.min(Math.max(perPage, 10), 200);
        model.addAttribute("folders", folders.findAllByOrderByCreatedAtDesc());
        model.addAttribute("page", page);
        model.addAttribute("perPage", perPage);
        if (folderId != null) {
            LogFolder selected = folders.findById(folderId).orElse(null);
            model.addAttribute("selectedFolder", selected);
            if (selected != null) {
                Page<LogData> pagination =
                        logs.findByFolderIdOrderByDateDesc(folderId, PageRequest.of(page - 1, perPage));
                model.addAttribute("logsPagination", pagination);
                model.addAttribute("groupedLogs", group(pagination.getContent()));
            }
        }
        return "logs";
    }

    @PostMapping("/create_folder")
    public String createFolder(@RequestParam("folder_name") String name, RedirectAttributes redirectAttributes) {
        if (name != null && !name.isBlank()) {
            LogFolder folder = new LogFolder();
            folder.setName(name);
            folders.save(folder);
            redirectAttributes.addFlashAttribute("success", "Folder '" + name + "' created!");
        }
        return "redirect:/logs";
    }

    @PostMapping("/delete_folder/{folderId}")
    @Transactional
    public String deleteFolder(@PathVariable Long folderId, RedirectAttributes redirectAttributes) {
        logs.deleteByFolderId(folderId);
        folders.deleteById(folderId);
        redirectAttributes.addFlashAttribute("success", "Folder deleted successfully!");
        return "redirect:/logs";
    }

    @PostMapping("/delete_logs_day")
    @Transactional
    public String deleteDay(
            @RequestParam("folder_id") Long folderId,
            @RequestParam String day,
            RedirectAttributes redirectAttributes) {
        if (folderId == null || day == null || day.isBlank()) {
            redirectAttributes.addFlashAttribute("error", "Invalid day selection.");
            return "redirect:/logs?folder_id=" + folderId;
        }
        int deleted = logs.deleteByFolderIdAndDateStartingWith(folderId, day);
        redirectAttributes.addFlashAttribute("success", "Deleted " + deleted + " logs for " + day + ".");
        return "redirect:/logs?folder_id=" + folderId;
    }

    @PostMapping("/add_log")
    public String addLog(
            @RequestParam("folder_id") Long folderId,
            @RequestParam("customer_name") String customerName,
            @RequestParam(name = "analysis_name", required = false) String analysisName,
            @RequestParam(required = false) String elements,
            @RequestParam(name = "other_info", required = false) String otherInfo) {
        LogData log = new LogData();
        log.setFolderId(folderId);
        log.setDate(LocalDate.now().toString());
        log.setCustomerName(customerName);
        log.setAnalysisName(analysisName);
        log.setElements(elements);
        log.setOtherInfo(otherInfo);
        logs.save(log);
        return "redirect:/logs?folder_id=" + folderId;
    }

    @PostMapping("/edit_log/{logId}")
    @ResponseBody
    public ResponseEntity<Void> editLog(
            @PathVariable Long logId,
            @RequestParam("customer_name") String customerName,
            @RequestParam("analysis_name") String analysisName,
            @RequestParam String elements,
            @RequestParam("other_info") String otherInfo) {
        LogData log = logs.findById(logId).orElseThrow();
        log.setCustomerName(customerName);
        log.setAnalysisName(analysisName);
        log.setElements(elements);
        log.setOtherInfo(otherInfo);
        logs.save(log);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/delete_log/{logId}")
    public String deleteLog(@PathVariable Long logId) {
        LogData log = logs.findById(logId).orElseThrow();
        Long folderId = log.getFolderId();
        logs.delete(log);
        return "redirect:/logs?folder_id=" + folderId;
    }

    @PostMapping("/upload_logs")
    public String upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam("folder_id") Long folderId,
            HttpSession session,
            RedirectAttributes redirectAttributes) {
        if (file == null || file.isEmpty() || folderId == null) {
            redirectAttributes.addFlashAttribute("error", "Invalid file upload!");
            return "redirect:/logs";
        }
        try {
            String batchId = UUID.randomUUID().toString();
            int imported = 0;
            for (Map<String, String> row : importer.read(file)) {
                LogData log = new LogData();
                log.setFolderId(folderId);
                log.setDate(importer.normalizeDate(importer.get(row, LocalDate.now().toString(), "Date")));
                log.setCustomerName(importer.get(row, "Unknown", "NAME"));
                log.setAnalysisName(importer.get(row, "", "ANALYSIS"));
                log.setElements(importer.get(row, "", "ELEMENTS"));
                log.setOtherInfo(importer.get(row, "", "OTHER INFO"));
                log.setExtraData(row.toString());
                log.setImportBatch(batchId);
                logs.save(log);
                imported++;
            }
            session.setAttribute("last_import_batch", batchId);
            redirectAttributes.addFlashAttribute("success", imported + " rows imported successfully!");
            return "redirect:/logs?folder_id=" + folderId;
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", "Invalid file upload!");
            return "redirect:/logs?folder_id=" + folderId;
        }
    }

    @PostMapping("/undo_import/{folderId}")
    @Transactional
    public String undo(@PathVariable Long folderId, HttpSession session, RedirectAttributes redirectAttributes) {
        Object batch = session.getAttribute("last_import_batch");
        if (batch == null) {
            redirectAttributes.addFlashAttribute("warning", "No recent import found!");
            return "redirect:/logs?folder_id=" + folderId;
        }
        int deleted = logs.deleteByImportBatch(batch.toString());
        session.removeAttribute("last_import_batch");
        redirectAttributes.addFlashAttribute("success", deleted + " imported rows reverted successfully!");
        return "redirect:/logs?folder_id=" + folderId;
    }

    @GetMapping("/download_logs/{folderId}")
    public ResponseEntity<byte[]> download(@PathVariable Long folderId) {
        byte[] excel = reports.logsExcel("Logs", logs.findByFolderIdOrderByDateDesc(folderId));
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=logs.xlsx")
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(excel);
    }

    @PostMapping("/send_day_logs")
    public String sendDay(
            @RequestParam("folder_id") Long folderId,
            @RequestParam String date,
            @RequestParam(required = false) String email,
            RedirectAttributes redirectAttributes) {
        if (email == null || email.isBlank()) {
            redirectAttributes.addFlashAttribute("warning", "Email field is required!");
            return "redirect:/logs?folder_id=" + folderId;
        }
        List<LogData> dayLogs = logs.findByFolderIdAndDate(folderId, date);
        sendReport(email, "Day Logs Report - " + date, "CHLOROS DAY LOG REPORT", "Date: " + date, dayLogs, "day_logs_" + date);
        redirectAttributes.addFlashAttribute("success", "Day Logs sent successfully!");
        return "redirect:/logs?folder_id=" + folderId;
    }

    @PostMapping("/send_month_logs")
    public String sendMonth(
            @RequestParam("folder_id") Long folderId,
            @RequestParam String month,
            @RequestParam(required = false) String email,
            RedirectAttributes redirectAttributes) {
        if (email == null || email.isBlank()) {
            redirectAttributes.addFlashAttribute("warning", "Email field is required!");
            return "redirect:/logs?folder_id=" + folderId;
        }
        List<LogData> monthLogs = logs.findByFolderId(folderId).stream()
                .filter(log -> log.getDate() != null && log.getDate().startsWith(month))
                .toList();
        sendReport(
                email,
                "Month Logs Report - " + month,
                "CHLOROS MONTH LOG REPORT",
                "Month: " + month,
                monthLogs,
                "month_logs_" + month);
        redirectAttributes.addFlashAttribute("success", "Month Logs sent successfully!");
        return "redirect:/logs?folder_id=" + folderId;
    }

    private void sendReport(
            String email, String subject, String title, String subtitle, List<LogData> rows, String basename) {
        byte[] excel = reports.logsExcel(title, rows);
        byte[] pdf = reports.logsPdf(title, subtitle, rows);
        mailService.send(
                email,
                subject,
                "Hello,\n\nPlease find attached the report.\n\nRegards,\nChloros Team",
                List.of(
                        new MailService.Attachment(
                                basename + ".xlsx",
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                excel),
                        new MailService.Attachment(basename + ".pdf", "application/pdf", pdf)));
    }

    private Map<String, Map<String, Map<String, List<LogData>>>> group(List<LogData> items) {
        Map<String, Map<String, Map<String, List<LogData>>>> grouped = new LinkedHashMap<>();
        for (LogData log : items) {
            String month = "Unknown";
            String date = log.getDate() == null ? "Unknown" : log.getDate().substring(0, Math.min(10, log.getDate().length()));
            try {
                month = LocalDate.parse(date).format(DateTimeFormatter.ofPattern("yyyy-MM"));
            } catch (Exception ignored) {
                // keep Unknown
            }
            String client = log.getCustomerName() == null || log.getCustomerName().isBlank() ? "Unknown" : log.getCustomerName();
            grouped.computeIfAbsent(month, k -> new LinkedHashMap<>())
                    .computeIfAbsent(date, k -> new LinkedHashMap<>())
                    .computeIfAbsent(client, k -> new java.util.ArrayList<>())
                    .add(log);
        }
        return grouped;
    }
}
