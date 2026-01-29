package com.bareun.contract.contracts.engine;

import org.springframework.stereotype.Component;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class MaskingProcessor {

    private static final Pattern PHONE_PATTERN = Pattern.compile("01[016789][-.]?\\d{3,4}[-.]?\\d{4}");

    private static final Pattern RRN_PATTERN = Pattern.compile("\\d{6}[- ]?[1-4]\\d{6}");

    private static final Pattern EMAIL_PATTERN = Pattern.compile("[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}");

    public String mask(String text) {
        if (text == null || text.isEmpty()) return text;

        String maskedText = text;

        Matcher phoneMatcher = PHONE_PATTERN.matcher(maskedText);
        while (phoneMatcher.find()) {
            String origin = phoneMatcher.group();
            String masked = origin.substring(0, origin.length() - 4) + "****";
            maskedText = maskedText.replace(origin, masked);
        }

        Matcher rrnMatcher = RRN_PATTERN.matcher(maskedText);
        while (rrnMatcher.find()) {
            String origin = rrnMatcher.group();
            String masked = origin.substring(0, origin.length() - 7) + "*******";
            maskedText = maskedText.replace(origin, masked);
        }

        Matcher emailMatcher = EMAIL_PATTERN.matcher(maskedText);
        while (emailMatcher.find()) {
            String origin = emailMatcher.group();
            int atIndex = origin.indexOf("@");
            String prefix = origin.substring(0, Math.min(atIndex, 3));
            String masked = prefix + "***" + origin.substring(atIndex);
            maskedText = maskedText.replace(origin, masked);
        }

        return maskedText;
    }
}