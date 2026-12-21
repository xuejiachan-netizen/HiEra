package com.hiera.mandate;

/** Glob-style matching for merchant identifiers: {@code *.example.com} matches {@code api.example.com}. */
public final class MerchantPattern {

    private MerchantPattern() {
    }

    public static boolean matches(String pattern, String merchant) {
        if (pattern == null || merchant == null) {
            return false;
        }
        if (pattern.equals("*")) {
            return true;
        }
        if (!pattern.contains("*")) {
            return pattern.equalsIgnoreCase(merchant);
        }
        String regex = pattern
                .replace(".", "\\.")
                .replace("*", ".*");
        return merchant.toLowerCase().matches(regex.toLowerCase());
    }
}
