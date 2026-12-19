package com.chloros.usermanagement.web;

import com.chloros.usermanagement.model.AppUser;
import com.chloros.usermanagement.repository.AppUserRepository;
import com.chloros.usermanagement.service.CurrentUserService;
import java.util.Set;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class UserAdminController {

    private static final Set<String> ROLES = Set.of("Client", "Employee", "Admin");

    private final AppUserRepository users;
    private final CurrentUserService currentUserService;

    public UserAdminController(AppUserRepository users, CurrentUserService currentUserService) {
        this.users = users;
        this.currentUserService = currentUserService;
    }

    @GetMapping("/users")
    public String users(Model model) {
        model.addAttribute("users", users.findAll());
        return "users";
    }

    @PostMapping("/users/change_role/{userId}")
    public String changeRole(
            @PathVariable Long userId, @RequestParam String role, RedirectAttributes redirectAttributes) {
        AppUser current = currentUserService.requireUser();
        AppUser user = users.findById(userId).orElseThrow();
        if (user.getId().equals(current.getId())) {
            redirectAttributes.addFlashAttribute("warning", "You cannot change your own role.");
        } else if (!ROLES.contains(role)) {
            redirectAttributes.addFlashAttribute("error", "Invalid role selected.");
        } else {
            user.setRole(role);
            users.save(user);
            redirectAttributes.addFlashAttribute("success", user.getUsername() + "'s role changed to " + role + ".");
        }
        return "redirect:/users";
    }

    @PostMapping("/users/delete/{userId}")
    public String delete(@PathVariable Long userId, RedirectAttributes redirectAttributes) {
        AppUser current = currentUserService.requireUser();
        AppUser user = users.findById(userId).orElseThrow();
        if (user.getId().equals(current.getId())) {
            redirectAttributes.addFlashAttribute("warning", "You cannot delete yourself.");
        } else {
            users.delete(user);
            redirectAttributes.addFlashAttribute("success", "User " + user.getUsername() + " deleted successfully.");
        }
        return "redirect:/users";
    }

    @GetMapping("/employees")
    public String employees(Model model) {
        model.addAttribute("employees", users.findByRoleOrderByCreatedAtDesc("Employee"));
        return "employees";
    }
}
