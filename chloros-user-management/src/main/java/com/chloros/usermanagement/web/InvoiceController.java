package com.chloros.usermanagement.web;

import com.chloros.usermanagement.model.AppUser;
import com.chloros.usermanagement.model.Customer;
import com.chloros.usermanagement.model.Invoice;
import com.chloros.usermanagement.repository.CustomerRepository;
import com.chloros.usermanagement.repository.InvoiceRepository;
import com.chloros.usermanagement.service.CurrentUserService;
import com.chloros.usermanagement.service.FileStorageService;
import com.chloros.usermanagement.service.MailService;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.file.Files;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class InvoiceController {

    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern INITIAL = Pattern.compile("\\b\\w");

    private final InvoiceRepository invoices;
    private final CustomerRepository customers;
    private final CurrentUserService currentUserService;
    private final FileStorageService storage;
    private final MailService mailService;

    public InvoiceController(
            InvoiceRepository invoices,
            CustomerRepository customers,
            CurrentUserService currentUserService,
            FileStorageService storage,
            MailService mailService) {
        this.invoices = invoices;
        this.customers = customers;
        this.currentUserService = currentUserService;
        this.storage = storage;
        this.mailService = mailService;
    }

    @GetMapping("/invoices")
    public String invoices(@RequestParam(name = "status_filter", required = false) String statusFilter, Model model) {
        AppUser user = currentUserService.requireUser();
        if ("Client".equals(user.getRole())) {
            List<Invoice> list = invoices.findByCustomerEmailIgnoreCaseOrderByCreatedAtDesc(user.getEmail());
            if (statusFilter != null && !statusFilter.isBlank()) {
                list = list.stream()
                        .filter(i -> i.getStatus() != null && i.getStatus().trim().equalsIgnoreCase(statusFilter.trim()))
                        .toList();
            }
            model.addAttribute("invoices", list);
            model.addAttribute("customer", customers.findByEmailIgnoreCase(user.getEmail()).orElse(null));
            model.addAttribute("clientView", true);
            model.addAttribute("statusFilter", statusFilter);
            return "invoices";
        }
        if (statusFilter != null && !statusFilter.isBlank()) {
            model.addAttribute("invoices", invoices.findByNormalizedStatus(statusFilter.trim()));
            model.addAttribute("customer", null);
            model.addAttribute("statusFilter", statusFilter);
            model.addAttribute("clientView", false);
            return "invoices";
        }
        model.addAttribute("customers", customers.findAllByOrderByNameAsc());
        model.addAttribute("clientView", false);
        return "invoices";
    }

    @GetMapping("/invoices/customer/{customerId}")
    public String byCustomer(
            @PathVariable Long customerId,
            @RequestParam(name = "status_filter", required = false) String statusFilter,
            Model model) {
        Customer customer = customers.findById(customerId).orElseThrow();
        List<Invoice> list = invoices.findByCustomerIdOrderByCreatedAtDesc(customerId);
        if (statusFilter != null && !statusFilter.isBlank()) {
            list = list.stream()
                    .filter(i -> i.getStatus() != null && i.getStatus().equals(statusFilter))
                    .toList();
        }
        model.addAttribute("customer", customer);
        model.addAttribute("invoices", list);
        model.addAttribute("customerFolder", true);
        model.addAttribute("clientView", false);
        model.addAttribute("statusFilter", statusFilter);
        return "invoices";
    }

    @PostMapping("/invoices/upload")
    public String upload(
            @RequestParam("invoice_file") MultipartFile file,
            @RequestParam("customer_id") Long customerId,
            @RequestParam("total_amount") String totalAmount,
            RedirectAttributes redirectAttributes) {
        if (file == null || file.isEmpty() || totalAmount == null || totalAmount.isBlank()) {
            redirectAttributes.addFlashAttribute("error", "Missing file, customer, or amount.");
            return "redirect:/invoices";
        }
        Customer customer = customers.findById(customerId).orElse(null);
        if (customer == null) {
            redirectAttributes.addFlashAttribute("error", "Customer not found.");
            return "redirect:/invoices";
        }
        Matcher matcher = INITIAL.matcher(customer.getName());
        StringBuilder initials = new StringBuilder();
        while (matcher.find() && initials.length() < 2) {
            initials.append(matcher.group().toUpperCase());
        }
        LocalDate now = LocalDate.now(ZoneOffset.UTC);
        Instant start = now.withDayOfMonth(1).atStartOfDay().toInstant(ZoneOffset.UTC);
        Instant end = now.plusMonths(1).withDayOfMonth(1).atStartOfDay().toInstant(ZoneOffset.UTC);
        long seq = invoices.countByCreatedAtBetween(start, end) + 1;
        String invoiceNumber = "INV-" + initials + "-" + now.format(DateTimeFormatter.ofPattern("yyyyMM")) + "-"
                + String.format("%03d", seq);
        try {
            String stored = storage.storeInvoice(
                    "customer_" + customerId + "/" + invoiceNumber + "_" + file.getOriginalFilename(), file);
            Invoice invoice = new Invoice();
            invoice.setCustomer(customer);
            invoice.setInvoiceNumber(invoiceNumber);
            invoice.setTotalAmount(Double.parseDouble(totalAmount));
            invoice.setStatus("Pending");
            invoice.setFilePath(stored);
            invoice.setAmountPaid(0.0);
            invoices.save(invoice);
            redirectAttributes.addFlashAttribute("success", "Invoice " + invoiceNumber + " uploaded successfully!");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", "Failed to upload invoice: " + ex.getMessage());
        }
        return "redirect:/invoices/customer/" + customerId;
    }

    @GetMapping("/invoices/view/{invoiceId}")
    public ResponseEntity<FileSystemResource> view(@PathVariable Long invoiceId) {
        Invoice invoice = invoices.findById(invoiceId).orElseThrow();
        FileSystemResource resource = new FileSystemResource(storage.resolveStored(invoice.getFilePath()));
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + invoice.getInvoiceNumber() + ".pdf\"")
                .body(resource);
    }

    @GetMapping("/invoices/download/{invoiceId}")
    public ResponseEntity<FileSystemResource> download(@PathVariable Long invoiceId) {
        Invoice invoice = invoices.findById(invoiceId).orElseThrow();
        FileSystemResource resource = new FileSystemResource(storage.resolveStored(invoice.getFilePath()));
        String filename = storage.resolveStored(invoice.getFilePath()).getFileName().toString();
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .body(resource);
    }

    @PostMapping("/invoices/send_email/{invoiceId}")
    public String sendEmail(
            @PathVariable Long invoiceId,
            @RequestParam("recipient_email") String recipientEmail,
            @RequestParam(name = "email_message", required = false) String emailMessage,
            HttpServletRequest request,
            RedirectAttributes redirectAttributes) {
        Invoice invoice = invoices.findById(invoiceId).orElseThrow();
        Customer customer = invoice.getCustomer();
        if (recipientEmail == null || recipientEmail.isBlank()) {
            redirectAttributes.addFlashAttribute("error", "Please provide a recipient email.");
            return back(request, customer.getId());
        }
        if (!EMAIL.matcher(recipientEmail.trim()).matches()) {
            redirectAttributes.addFlashAttribute("error", "Invalid email format.");
            return back(request, customer.getId());
        }
        String body = (emailMessage == null || emailMessage.isBlank())
                ? "Hello " + customer.getName() + ",\n\nPlease find attached your invoice " + invoice.getInvoiceNumber() + "."
                : emailMessage;
        try {
            byte[] data = Files.readAllBytes(storage.resolveStored(invoice.getFilePath()));
            String filename = storage.resolveStored(invoice.getFilePath()).getFileName().toString();
            mailService.send(
                    recipientEmail.trim(),
                    "Invoice " + invoice.getInvoiceNumber(),
                    body,
                    List.of(new MailService.Attachment(filename, "application/pdf", data)));
            if (invoice.getAmountPaid() < invoice.getTotalAmount()) {
                invoice.setStatus("Sent");
                invoices.save(invoice);
            }
            redirectAttributes.addFlashAttribute("success", "Invoice sent to " + recipientEmail + " successfully!");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", "Failed to send email: " + ex.getMessage());
        }
        return back(request, customer.getId());
    }

    @PostMapping("/update_payment/{invoiceId}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> updatePayment(
            @PathVariable Long invoiceId, @RequestBody Map<String, Object> payload) {
        Invoice invoice = invoices.findById(invoiceId).orElseThrow();
        try {
            double amount = Double.parseDouble(String.valueOf(payload.getOrDefault("amount", "0")));
            invoice.setAmountPaid(amount);
            if (invoice.getAmountPaid() >= invoice.getTotalAmount()) {
                invoice.setStatus("Paid");
            } else {
                invoice.setStatus("Sent".equalsIgnoreCase(invoice.getStatus() == null ? "" : invoice.getStatus().trim())
                        ? "Sent"
                        : "Pending");
            }
            invoices.save(invoice);
            return ResponseEntity.ok(Map.of(
                    "success", true, "new_paid_amount", invoice.getAmountPaid(), "new_status", invoice.getStatus()));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "error", ex.getMessage()));
        }
    }

    @PostMapping("/invoices/mark_sent/{invoiceId}")
    public String markSent(@PathVariable Long invoiceId, HttpServletRequest request, RedirectAttributes redirectAttributes) {
        Invoice invoice = invoices.findById(invoiceId).orElseThrow();
        if (invoice.getAmountPaid() >= invoice.getTotalAmount()) {
            redirectAttributes.addFlashAttribute("info", "Invoice is already fully paid.");
            return back(request, invoice.getCustomer().getId());
        }
        invoice.setStatus("Sent");
        invoices.save(invoice);
        redirectAttributes.addFlashAttribute("success", "Invoice marked as Sent.");
        return back(request, invoice.getCustomer().getId());
    }

    @PostMapping("/invoices/delete/{invoiceId}")
    public String delete(@PathVariable Long invoiceId, HttpServletRequest request, RedirectAttributes redirectAttributes) {
        Invoice invoice = invoices.findById(invoiceId).orElseThrow();
        Long customerId = invoice.getCustomer().getId();
        try {
            storage.deleteIfExists(storage.resolveStored(invoice.getFilePath()));
            invoices.delete(invoice);
            redirectAttributes.addFlashAttribute("success", "Invoice deleted successfully.");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", "Failed to delete invoice: " + ex.getMessage());
        }
        return back(request, customerId);
    }

    private String back(HttpServletRequest request, Long customerId) {
        String referer = request.getHeader("Referer");
        if (referer != null && !referer.isBlank()) {
            return "redirect:" + referer;
        }
        return "redirect:/invoices/customer/" + customerId;
    }
}
