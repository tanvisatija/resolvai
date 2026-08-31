package com.resolveai.auth;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

@Component
public class PasswordValidator {

    private static final Pattern UPPER = Pattern.compile("[A-Z]");
    private static final Pattern LOWER = Pattern.compile("[a-z]");
    private static final Pattern DIGIT = Pattern.compile("[0-9]");
    private static final Pattern SPECIAL = Pattern.compile("[^A-Za-z0-9]");

    public List<String> validate(String password) {
        List<String> errors = new ArrayList<>();
        if (password == null || password.length() < 8) {
            errors.add("Password must be at least 8 characters");
        }
        if (password != null) {
            if (!UPPER.matcher(password).find()) {
                errors.add("Password must contain an uppercase letter");
            }
            if (!LOWER.matcher(password).find()) {
                errors.add("Password must contain a lowercase letter");
            }
            if (!DIGIT.matcher(password).find()) {
                errors.add("Password must contain a digit");
            }
            if (!SPECIAL.matcher(password).find()) {
                errors.add("Password must contain a special character");
            }
        }
        return errors;
    }

    public void assertValid(String password) {
        List<String> errors = validate(password);
        if (!errors.isEmpty()) {
            throw new com.resolveai.common.BusinessException(
                    org.springframework.http.HttpStatus.BAD_REQUEST,
                    "INVALID_PASSWORD",
                    String.join("; ", errors)
            );
        }
    }
}
