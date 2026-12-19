package com.chloros.usermanagement.web;

import com.chloros.usermanagement.model.AppUser;
import com.chloros.usermanagement.repository.AppUserRepository;
import com.chloros.usermanagement.service.MailService;
import com.chloros.usermanagement.service.PasswordRules;
import jakarta.servlet.http.HttpServletRequest;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AuthController {

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final MailService mailService;
    private final SecureRandom random = new SecureRandom();

    public AuthController(AppUserRepository users, PasswordEncoder passwordEncoder, MailService mailService) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.mailService = mailService;
    }

    @GetMapping("/")
    public String index() {
        return "redirect:/login";
    }

    @GetMapping("/login")
    public String login(Authentication authentication, HttpServletRequest request, Model model) {
        if (authentication != null && authentication.isAuthenticated() && !"anonymousUser".equals(authentication.getPrincipal())) {
            return "redirect:/dashboard";
        }
        Object error = request.getSession().getAttribute("loginError");
        if (error != null) {
            model.addAttribute("error", error.toString());
            request.getSession().removeAttribute("loginError");
        }
        if (request.getParameter("logout") != null) {
            model.addAttribute("info", "Logged out successfully.");
        }
        return "login";
    }

    @GetMapping("/register")
    public String registerForm() {
        return "register";
    }

    @PostMapping("/register")
    public String register(
            @RequestParam String username,
            @RequestParam String email,
            @RequestParam String password,
            @RequestParam("confirm_password") String confirmPassword,
            Model model,
            RedirectAttributes redirectAttributes) {
        model.addAttribute("username", username);
        model.addAttribute("email", email);
        if (username == null || username.isBlank()) {
            model.addAttribute("usernameError", "Username is required.");
            return "register";
        }
        if (users.existsByUsername(username)) {
            model.addAttribute("usernameError", "Username already taken.");
            return "register";
        }
        if (users.existsByEmail(email)) {
            model.addAttribute("emailError", "Email already registered.");
            return "register";
        }
        List<String> passwordErrors = PasswordRules.validateRegistration(password, confirmPassword);
        if (!passwordErrors.isEmpty()) {
            model.addAttribute("passwordErrors", passwordErrors);
            return "register";
        }
        AppUser user = new AppUser();
        user.setUsername(username.trim());
        user.setEmail(email.trim());
        user.setPassword(passwordEncoder.encode(password));
        user.setRole("Client");
        users.save(user);
        redirectAttributes.addFlashAttribute("success", "Account created successfully for " + username + " as Client!");
        return "redirect:/login";
    }

    @GetMapping("/forgot-password")
    public String forgotForm() {
        return "forgot_password";
    }

    @PostMapping("/forgot-password")
    public String forgot(@RequestParam String email, RedirectAttributes redirectAttributes) {
        return users.findByEmail(email)
                .map(user -> {
                    String otp = String.format("%06d", random.nextInt(1_000_000));
                    user.setOtp(otp);
                    user.setOtpExpiry(Instant.now().plus(5, ChronoUnit.MINUTES));
                    users.save(user);
                    mailService.send(
                            user.getEmail(),
                            "Your OTP for Chloros User Management password reset",
                            "Hello " + user.getUsername() + ",\n\nYour OTP is: " + otp + "\nIt will expire in 5 minutes.");
                    redirectAttributes.addFlashAttribute("info", "OTP sent to " + user.getEmail() + ". Check your email.");
                    return "redirect:/verify_otp/" + user.getEmail();
                })
                .orElseGet(() -> {
                    redirectAttributes.addFlashAttribute("error", "Email not found. Please enter a registered email.");
                    return "redirect:/forgot-password";
                });
    }

    @GetMapping("/verify_otp/{email}")
    public String verifyForm(@PathVariable String email, Model model, RedirectAttributes redirectAttributes) {
        if (users.findByEmail(email).isEmpty()) {
            redirectAttributes.addFlashAttribute("error", "User not found. Please check the email or request a new OTP.");
            return "redirect:/forgot-password";
        }
        model.addAttribute("email", email);
        return "verify_otp";
    }

    @PostMapping("/verify_otp/{email}")
    public String verify(
            @PathVariable String email,
            @RequestParam String otp,
            @RequestParam("new_password") String newPassword,
            @RequestParam("confirm_password") String confirmPassword,
            Model model,
            RedirectAttributes redirectAttributes) {
        AppUser user = users.findByEmail(email).orElse(null);
        if (user == null) {
            redirectAttributes.addFlashAttribute("error", "User not found. Please check the email or request a new OTP.");
            return "redirect:/forgot-password";
        }
        List<String> errors = PasswordRules.validateReset(newPassword, confirmPassword);
        if (!errors.isEmpty()) {
            model.addAttribute("email", email);
            model.addAttribute("error", String.join(" ", errors));
            return "verify_otp";
        }
        boolean valid = user.getOtp() != null
                && user.getOtp().equals(otp)
                && user.getOtpExpiry() != null
                && user.getOtpExpiry().isAfter(Instant.now());
        if (!valid) {
            model.addAttribute("email", email);
            model.addAttribute("error", "Invalid or expired OTP.");
            return "verify_otp";
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        user.setOtp(null);
        user.setOtpExpiry(null);
        users.save(user);
        redirectAttributes.addFlashAttribute("success", "Password reset successful. You can now login.");
        return "redirect:/login";
    }
}
