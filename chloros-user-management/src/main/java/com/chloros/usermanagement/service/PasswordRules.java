package com.chloros.usermanagement.service;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public final class PasswordRules {

    private static final Pattern UPPER = Pattern.compile(".*[A-Z].*");
    private static final Pattern LOWER = Pattern.compile(".*[a-z].*");
    private static final Pattern DIGIT = Pattern.compile(".*\\d.*");
    private static final Pattern SPECIAL = Pattern.compile(".*[\\W_].*");

    private PasswordRules() {}

    public static List<String> validateRegistration(String password, String confirm) {
        List<String> errors = new ArrayList<>();
        if (password == null || password.length() < 8) {
            errors.add("Password must be at least 8 characters.");
        }
        if (password == null || !UPPER.matcher(password).matches()) {
            errors.add("At least one uppercase letter required");
        }
        if (password == null || !LOWER.matcher(password).matches()) {
            errors.add("At least one lowercase letter required");
        }
        if (password == null || !DIGIT.matcher(password).matches()) {
            errors.add("At least one number required");
        }
        if (password == null || !SPECIAL.matcher(password).matches()) {
            errors.add("At least one special character required");
        }
        if (password == null || !password.equals(confirm)) {
            errors.add("Passwords must match.");
        }
        return errors;
    }

    public static List<String> validateReset(String password, String confirm) {
        List<String> errors = new ArrayList<>();
        if (password == null || password.length() < 8) {
            errors.add("Password must be at least 8 characters.");
        }
        if (password == null || !password.equals(confirm)) {
            errors.add("Passwords must match.");
        }
        return errors;
    }
}
