package com.chloros.usermanagement.security;

import com.chloros.usermanagement.repository.AppUserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class ChlorosUserDetailsService implements UserDetailsService {

    private final AppUserRepository users;

    public ChlorosUserDetailsService(AppUserRepository users) {
        this.users = users;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        return users.findByEmail(email)
                .map(ChlorosUserDetails::new)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
    }
}
