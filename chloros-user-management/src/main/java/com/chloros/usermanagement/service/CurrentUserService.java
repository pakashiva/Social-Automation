package com.chloros.usermanagement.service;

import com.chloros.usermanagement.model.AppUser;
import com.chloros.usermanagement.repository.AppUserRepository;
import com.chloros.usermanagement.security.ChlorosUserDetails;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
public class CurrentUserService {

    private final AppUserRepository users;

    public CurrentUserService(AppUserRepository users) {
        this.users = users;
    }

    public AppUser requireUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof ChlorosUserDetails details)) {
            throw new IllegalStateException("Not authenticated");
        }
        return users.findById(details.getId()).orElseThrow();
    }
}
