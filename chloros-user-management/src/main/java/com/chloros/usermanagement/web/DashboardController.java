package com.chloros.usermanagement.web;

import com.chloros.usermanagement.model.AppUser;
import com.chloros.usermanagement.repository.CustomerRepository;
import com.chloros.usermanagement.repository.DispatchStatusRepository;
import com.chloros.usermanagement.repository.InvoiceRepository;
import com.chloros.usermanagement.repository.RequirementRepository;
import com.chloros.usermanagement.service.CurrentUserService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class DashboardController {

    private final CurrentUserService currentUserService;
    private final RequirementRepository requirements;
    private final DispatchStatusRepository dispatches;
    private final InvoiceRepository invoices;
    private final CustomerRepository customers;

    public DashboardController(
            CurrentUserService currentUserService,
            RequirementRepository requirements,
            DispatchStatusRepository dispatches,
            InvoiceRepository invoices,
            CustomerRepository customers) {
        this.currentUserService = currentUserService;
        this.requirements = requirements;
        this.dispatches = dispatches;
        this.invoices = invoices;
        this.customers = customers;
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model, jakarta.servlet.http.HttpServletRequest request) {
        if (Boolean.TRUE.equals(request.getSession().getAttribute("accessDenied"))) {
            model.addAttribute("error", "You don't have permission to access this page.");
            request.getSession().removeAttribute("accessDenied");
        }
        AppUser user = currentUserService.requireUser();
        model.addAttribute("totalReqs", requirements.count());
        model.addAttribute("pendingDispatch", dispatches.countByStatus("Pending"));
        model.addAttribute("dispatchedCount", dispatches.countByStatus("Dispatched"));
        model.addAttribute("inprogressCount", dispatches.countByStatus("In Progress"));
        model.addAttribute("completedDispatch", dispatches.countByStatus("Completed"));
        model.addAttribute("deliveredCount", dispatches.countByStatus("Delivered"));
        model.addAttribute("invoicesPending", invoices.countByNormalizedStatus("pending"));
        model.addAttribute("invoicesSent", invoices.countByNormalizedStatus("sent"));
        model.addAttribute("invoicesPaid", invoices.countByNormalizedStatus("paid"));
        model.addAttribute("totalCustomers", customers.count());
        model.addAttribute("totalOrders", "Client".equals(user.getRole()) ? invoices.countByCustomerEmailIgnoreCase(user.getEmail()) : 0);
        model.addAttribute("currentRole", user.getRole());
        model.addAttribute("username", user.getUsername());
        return "dashboard";
    }
}
