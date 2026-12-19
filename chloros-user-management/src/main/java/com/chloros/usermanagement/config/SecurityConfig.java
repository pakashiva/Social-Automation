package com.chloros.usermanagement.config;

import com.chloros.usermanagement.security.ChlorosUserDetailsService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    DaoAuthenticationProvider authenticationProvider(
            ChlorosUserDetailsService userDetailsService, PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        provider.setHideUserNotFoundExceptions(false);
        return provider;
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(auth -> auth.requestMatchers(
                                "/",
                                "/login",
                                "/register",
                                "/forgot-password",
                                "/verify_otp/**",
                                "/css/**",
                                "/js/**",
                                "/images/**",
                                "/chloros_logo.png",
                                "/background.jpg",
                                "/a user symbol.png")
                        .permitAll()
                        .requestMatchers("/customers/**", "/employees", "/users/**")
                        .hasRole("ADMIN")
                        .requestMatchers(
                                "/training",
                                "/dispatch",
                                "/dispatch/**",
                                "/create_dispatch_folder",
                                "/delete_dispatch_folder/**",
                                "/add_dispatch",
                                "/edit_dispatch/**",
                                "/upload_dispatches",
                                "/delete_dispatch_day",
                                "/delete_dispatch/**",
                                "/upload_dispatch_report/**",
                                "/delete_dispatch_report/**",
                                "/send_dispatch_report/**",
                                "/logs",
                                "/logs/**",
                                "/create_folder",
                                "/delete_folder/**",
                                "/delete_logs_day",
                                "/add_log",
                                "/edit_log/**",
                                "/delete_log/**",
                                "/upload_logs",
                                "/undo_import/**",
                                "/download_logs/**",
                                "/send_day_logs",
                                "/send_month_logs")
                        .hasAnyRole("ADMIN", "EMPLOYEE")
                        .anyRequest()
                        .authenticated())
                .formLogin(form -> form.loginPage("/login")
                        .loginProcessingUrl("/login")
                        .usernameParameter("email")
                        .passwordParameter("password")
                        .defaultSuccessUrl("/dashboard", true)
                        .failureHandler((request, response, exception) -> {
                            String email = request.getParameter("email");
                            request.getSession()
                                    .setAttribute(
                                            "loginError",
                                            exception.getClass().getSimpleName().contains("Username")
                                                    ? "User not found. Please check your email."
                                                    : "Incorrect password. Please try again.");
                            response.sendRedirect("/login");
                        })
                        .permitAll())
                .logout(logout -> logout.logoutRequestMatcher(new AntPathRequestMatcher("/logout"))
                        .logoutSuccessUrl("/login?logout")
                        .invalidateHttpSession(true)
                        .deleteCookies("JSESSIONID"))
                .exceptionHandling(ex -> ex.accessDeniedHandler((request, response, accessDeniedException) -> {
                    request.getSession().setAttribute("accessDenied", true);
                    response.sendRedirect("/dashboard");
                }));
        return http.build();
    }
}
