package com.chloros.usermanagement.web;

import com.chloros.usermanagement.model.DispatchFolder;
import com.chloros.usermanagement.model.DispatchStatus;
import com.chloros.usermanagement.repository.DispatchFolderRepository;
import com.chloros.usermanagement.repository.DispatchStatusRepository;
import com.chloros.usermanagement.service.FileStorageService;
import com.chloros.usermanagement.service.MailService;
import com.chloros.usermanagement.service.SpreadsheetImportService;
import java.nio.file.Files;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class DispatchController {

    private final DispatchFolderRepository folders;
    private final DispatchStatusRepository dispatches;
    private final SpreadsheetImportService importer;
    private final FileStorageService storage;
    private final MailService mailService;

    public DispatchController(
            DispatchFolderRepository folders,
            DispatchStatusRepository dispatches,
            SpreadsheetImportService importer,
            FileStorageService storage,
            MailService mailService) {
        this.folders = folders;
        this.dispatches = dispatches;
        this.importer = importer;
        this.storage = storage;
        this.mailService = mailService;
    }

    @GetMapping("/dispatch")
    public String dispatch(
            @RequestParam(name = "folder_id", required = false) Long folderId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(name = "per_page", defaultValue = "50") int perPage,
            Model model) {
        page = Math.max(page, 1);
        perPage = Math.min(Math.max(perPage, 10), 200);
        PageRequest pageable = PageRequest.of(page - 1, perPage);
        DispatchFolder selected = folderId == null ? null : folders.findById(folderId).orElse(null);
        Page<DispatchStatus> pagination;
        if (selected != null) {
            pagination = (status == null || status.isBlank())
                    ? dispatches.findByFolderIdOrderByDispatchDateDesc(selected.getId(), pageable)
                    : dispatches.findByFolderIdAndStatusOrderByDispatchDateDesc(selected.getId(), status, pageable);
        } else if (status != null && !status.isBlank()) {
            pagination = dispatches.findByStatusOrderByDispatchDateDesc(status, pageable);
        } else {
            pagination = dispatches.findAllByOrderByDispatchDateDesc(pageable);
        }
        model.addAttribute("folders", folders.findAllByOrderByCreatedAtDesc());
        model.addAttribute("selectedFolder", selected);
        model.addAttribute("statusFilter", status);
        model.addAttribute("dispatchesPagination", pagination);
        model.addAttribute("groupedDispatches", group(pagination.getContent()));
        model.addAttribute("page", page);
        model.addAttribute("perPage", perPage);
        return "dispatch";
    }

    @PostMapping("/create_dispatch_folder")
    public String createFolder(@RequestParam("folder_name") String name, RedirectAttributes redirectAttributes) {
        DispatchFolder folder = new DispatchFolder();
        folder.setName(name);
        folders.save(folder);
        redirectAttributes.addFlashAttribute("success", "Folder created successfully!");
        return "redirect:/dispatch";
    }

    @PostMapping("/delete_dispatch_folder/{folderId}")
    @Transactional
    public String deleteFolder(@PathVariable Long folderId, RedirectAttributes redirectAttributes) {
        dispatches.deleteByFolderId(folderId);
        folders.deleteById(folderId);
        redirectAttributes.addFlashAttribute("success", "Folder deleted successfully!");
        return "redirect:/dispatch";
    }

    @PostMapping("/add_dispatch")
    public String add(
            @RequestParam("folder_id") Long folderId,
            @RequestParam("client_name") String clientName,
            @RequestParam(name = "analysis_name", required = false) String analysisName,
            @RequestParam(name = "assigned_to", required = false) String assignedTo,
            @RequestParam(name = "sample_count", required = false) Integer sampleCount,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String remarks,
            RedirectAttributes redirectAttributes) {
        DispatchStatus dispatch = new DispatchStatus();
        dispatch.setFolder(folders.findById(folderId).orElseThrow());
        dispatch.setClientName(clientName);
        dispatch.setAnalysisName(analysisName);
        dispatch.setAssignedTo(assignedTo);
        dispatch.setSampleCount(sampleCount == null ? 0 : sampleCount);
        dispatch.setStatus(status == null || status.isBlank() ? "Pending" : status);
        dispatch.setRemarks(remarks);
        dispatch.setDispatchDate(Instant.now());
        dispatches.save(dispatch);
        redirectAttributes.addFlashAttribute("success", "Dispatch added successfully!");
        return "redirect:/dispatch?folder_id=" + folderId;
    }

    @PostMapping("/edit_dispatch/{dispatchId}")
    @ResponseBody
    public ResponseEntity<Void> edit(
            @PathVariable Long dispatchId,
            @RequestParam("client_name") String clientName,
            @RequestParam("analysis_name") String analysisName,
            @RequestParam("assigned_to") String assignedTo,
            @RequestParam("sample_count") String sampleCount,
            @RequestParam String status,
            @RequestParam String remarks) {
        DispatchStatus dispatch = dispatches.findById(dispatchId).orElseThrow();
        dispatch.setClientName(clientName);
        dispatch.setAnalysisName(analysisName);
        dispatch.setAssignedTo(assignedTo);
        try {
            dispatch.setSampleCount(Integer.parseInt(sampleCount));
        } catch (NumberFormatException ex) {
            dispatch.setSampleCount(0);
        }
        dispatch.setStatus(status);
        dispatch.setRemarks(remarks);
        dispatches.save(dispatch);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/upload_dispatches")
    public String upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam("folder_id") Long folderId,
            RedirectAttributes redirectAttributes) {
        if (file == null || file.isEmpty() || folderId == null) {
            redirectAttributes.addFlashAttribute("error", "Invalid file upload!");
            return "redirect:/dispatch";
        }
        DispatchFolder folder = folders.findById(folderId).orElseThrow();
        try {
            int imported = 0;
            for (Map<String, String> row : importer.read(file)) {
                DispatchStatus dispatch = new DispatchStatus();
                dispatch.setFolder(folder);
                dispatch.setClientName(importer.get(row, "", "client", "client name", "name", "customer"));
                dispatch.setAnalysisName(importer.get(row, "", "analysis", "analysis name"));
                dispatch.setAssignedTo(importer.get(row, "", "assigned to", "assigned", "employee"));
                dispatch.setStatus(importer.get(row, "Pending", "status"));
                dispatch.setRemarks(importer.get(row, "", "remarks", "remark", "notes"));
                try {
                    dispatch.setSampleCount((int) Double.parseDouble(importer.get(row, "0", "samples", "sample count", "sample_count")));
                } catch (Exception ex) {
                    dispatch.setSampleCount(0);
                }
                String dateRaw = importer.get(row, "", "dispatch date", "date");
                if (!dateRaw.isBlank()) {
                    try {
                        dispatch.setDispatchDate(LocalDate.parse(importer.normalizeDate(dateRaw))
                                .atStartOfDay()
                                .toInstant(ZoneOffset.UTC));
                    } catch (Exception ex) {
                        dispatch.setDispatchDate(Instant.now());
                    }
                }
                dispatches.save(dispatch);
                imported++;
            }
            redirectAttributes.addFlashAttribute("success", imported + " dispatch rows imported successfully!");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", "Could not read the file. Upload a valid .xlsx or .csv.");
        }
        return "redirect:/dispatch?folder_id=" + folderId;
    }

    @PostMapping("/delete_dispatch_day")
    @Transactional
    public String deleteDay(
            @RequestParam("folder_id") Long folderId,
            @RequestParam String day,
            @RequestParam(name = "status_filter", required = false) String statusFilter,
            RedirectAttributes redirectAttributes) {
        String redirect = "/dispatch?folder_id=" + folderId + (statusFilter == null ? "" : "&status=" + statusFilter);
        if (folderId == null || day == null || "Unknown".equals(day)) {
            redirectAttributes.addFlashAttribute("error", "Invalid day selection.");
            return "redirect:" + redirect;
        }
        try {
            LocalDate target = LocalDate.parse(day);
            Instant start = target.atStartOfDay().toInstant(ZoneOffset.UTC);
            Instant end = target.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);
            int deleted = dispatches.deleteByFolderIdAndDispatchDateBetween(folderId, start, end);
            redirectAttributes.addFlashAttribute("success", "Deleted " + deleted + " dispatches for " + day + ".");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", "Invalid day format.");
        }
        return "redirect:" + redirect;
    }

    @PostMapping("/delete_dispatch/{dispatchId}")
    public String delete(@PathVariable Long dispatchId, RedirectAttributes redirectAttributes) {
        DispatchStatus dispatch = dispatches.findById(dispatchId).orElseThrow();
        Long folderId = dispatch.getFolder() == null ? null : dispatch.getFolder().getId();
        dispatches.delete(dispatch);
        redirectAttributes.addFlashAttribute("success", "Dispatch deleted successfully!");
        return folderId == null ? "redirect:/dispatch" : "redirect:/dispatch?folder_id=" + folderId;
    }

    @PostMapping("/upload_dispatch_report/{dispatchId}")
    public String uploadReport(
            @PathVariable Long dispatchId,
            @RequestParam("report_file") MultipartFile file,
            RedirectAttributes redirectAttributes) {
        DispatchStatus dispatch = dispatches.findById(dispatchId).orElseThrow();
        if (file != null && !file.isEmpty()) {
            try {
                String filename = StringUtils.cleanPath(file.getOriginalFilename() == null ? "report.pdf" : file.getOriginalFilename());
                storage.storeDispatchReport(filename, file);
                dispatch.setReportFile(filename);
                dispatch.setReportReceived(true);
                dispatches.save(dispatch);
                redirectAttributes.addFlashAttribute("success", "Report uploaded successfully!");
            } catch (Exception ex) {
                redirectAttributes.addFlashAttribute("error", "Could not upload report.");
            }
        }
        Long folderId = dispatch.getFolder() == null ? null : dispatch.getFolder().getId();
        return folderId == null ? "redirect:/dispatch" : "redirect:/dispatch?folder_id=" + folderId;
    }

    @GetMapping("/delete_dispatch_report/{dispatchId}")
    public String deleteReport(@PathVariable Long dispatchId, RedirectAttributes redirectAttributes) {
        DispatchStatus dispatch = dispatches.findById(dispatchId).orElseThrow();
        if (dispatch.getReportFile() != null) {
            storage.deleteIfExists(storage.dispatchReport(dispatch.getReportFile()));
            dispatch.setReportFile(null);
            dispatches.save(dispatch);
        }
        redirectAttributes.addFlashAttribute("success", "Report deleted successfully");
        Long folderId = dispatch.getFolder() == null ? null : dispatch.getFolder().getId();
        return folderId == null ? "redirect:/dispatch" : "redirect:/dispatch?folder_id=" + folderId;
    }

    @GetMapping("/dispatch_reports/{filename}")
    public ResponseEntity<byte[]> viewReport(@PathVariable String filename) throws Exception {
        byte[] data = Files.readAllBytes(storage.dispatchReport(filename));
        return ResponseEntity.ok().header("Content-Disposition", "inline; filename=\"" + filename + "\"").body(data);
    }

    @PostMapping("/send_dispatch_report/{dispatchId}")
    public String sendReport(
            @PathVariable Long dispatchId, @RequestParam(required = false) String email, RedirectAttributes redirectAttributes) {
        DispatchStatus dispatch = dispatches.findById(dispatchId).orElseThrow();
        if (email == null || email.isBlank()) {
            redirectAttributes.addFlashAttribute("error", "Email is required");
            return "redirect:/dispatch";
        }
        if (dispatch.getReportFile() == null) {
            redirectAttributes.addFlashAttribute("error", "No report uploaded");
            return "redirect:/dispatch";
        }
        try {
            byte[] data = Files.readAllBytes(storage.dispatchReport(dispatch.getReportFile()));
            mailService.send(
                    email,
                    "Dispatch Report - " + dispatch.getClientName(),
                    "Please find the attached report for: " + dispatch.getAnalysisName() + "\n\nRegards,\nChloros Team",
                    List.of(new MailService.Attachment(dispatch.getReportFile(), "application/octet-stream", data)));
            redirectAttributes.addFlashAttribute("success", "Report sent successfully");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", "Failed to send report: " + ex.getMessage());
        }
        Long folderId = dispatch.getFolder() == null ? null : dispatch.getFolder().getId();
        return folderId == null ? "redirect:/dispatch" : "redirect:/dispatch?folder_id=" + folderId;
    }

    private Map<String, List<DispatchStatus>> group(List<DispatchStatus> items) {
        Map<String, List<DispatchStatus>> grouped = new LinkedHashMap<>();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(ZoneOffset.UTC);
        for (DispatchStatus dispatch : items) {
            String day = dispatch.getDispatchDate() == null ? "Unknown" : formatter.format(dispatch.getDispatchDate());
            grouped.computeIfAbsent(day, k -> new java.util.ArrayList<>()).add(dispatch);
        }
        return grouped;
    }
}
