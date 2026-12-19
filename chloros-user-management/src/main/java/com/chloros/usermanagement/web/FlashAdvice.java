package com.chloros.usermanagement.web;

import com.chloros.usermanagement.model.AppUser;
import com.chloros.usermanagement.service.CurrentUserService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class FlashAdvice {

    private final CurrentUserService currentUserService;

    public FlashAdvice(CurrentUserService currentUserService) {
        this.currentUserService = currentUserService;
    }

    @ModelAttribute("currentUser")
    public AppUser currentUser(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated() || "anonymousUser".equals(authentication.getPrincipal())) {
            return null;
        }
        try {
            return currentUserService.requireUser();
        } catch (Exception ex) {
            return null;
        }
    }
}
