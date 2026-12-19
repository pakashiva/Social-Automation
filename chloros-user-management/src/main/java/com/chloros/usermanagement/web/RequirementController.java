package com.chloros.usermanagement.web;

import com.chloros.usermanagement.model.AppUser;
import com.chloros.usermanagement.model.Requirement;
import com.chloros.usermanagement.repository.RequirementRepository;
import com.chloros.usermanagement.service.CurrentUserService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class RequirementController {

    private final RequirementRepository requirements;
    private final CurrentUserService currentUserService;

    public RequirementController(RequirementRepository requirements, CurrentUserService currentUserService) {
        this.requirements = requirements;
        this.currentUserService = currentUserService;
    }

    @GetMapping("/requirements")
    public String view(Model model, RedirectAttributes redirectAttributes) {
        AppUser user = currentUserService.requireUser();
        if ("Client".equals(user.getRole())) {
            return "requirements";
        }
        if ("Admin".equals(user.getRole()) || "Employee".equals(user.getRole())) {
            model.addAttribute("requirements", requirements.findAllByOrderByCreatedAtDesc());
            return "requirements";
        }
        redirectAttributes.addFlashAttribute("error", "You don't have permission to access this page.");
        return "redirect:/dashboard";
    }

    @PostMapping("/requirements")
    public String submit(
            @RequestParam(required = false) String title,
            @RequestParam(required = false) String description,
            RedirectAttributes redirectAttributes) {
        AppUser user = currentUserService.requireUser();
        if (!"Client".equals(user.getRole())) {
            redirectAttributes.addFlashAttribute("error", "You don't have permission to access this page.");
            return "redirect:/dashboard";
        }
        if (title == null || title.isBlank() || description == null || description.isBlank()) {
            redirectAttributes.addFlashAttribute("error", "Both title and description are required!");
            return "redirect:/requirements";
        }
        Requirement requirement = new Requirement();
        requirement.setClient(user);
        requirement.setTitle(title);
        requirement.setDescription(description);
        requirements.save(requirement);
        redirectAttributes.addFlashAttribute("success", "Requirement submitted successfully!");
        return "redirect:/requirements";
    }
}
