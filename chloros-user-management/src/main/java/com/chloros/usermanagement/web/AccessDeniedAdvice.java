package com.chloros.usermanagement.web;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@ControllerAdvice
public class AccessDeniedAdvice {

    @ExceptionHandler(AccessDeniedException.class)
    public String handleAccessDenied(RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute("error", "You don't have permission to access this page.");
        return "redirect:/dashboard";
    }
}
