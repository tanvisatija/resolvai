package com.resolveai.common;

import org.owasp.html.PolicyFactory;
import org.owasp.html.Sanitizers;
import org.springframework.stereotype.Component;

@Component
public class HtmlSanitizer {

    private final PolicyFactory policy = Sanitizers.FORMATTING.and(Sanitizers.LINKS).and(Sanitizers.BLOCKS);

    public String sanitize(String input) {
        if (input == null) {
            return null;
        }
        return policy.sanitize(input);
    }

    public String sanitizePlainText(String input) {
        if (input == null) {
            return null;
        }
        return Sanitizers.FORMATTING.and(Sanitizers.LINKS).sanitize(input).replaceAll("<[^>]*>", "");
    }
}
