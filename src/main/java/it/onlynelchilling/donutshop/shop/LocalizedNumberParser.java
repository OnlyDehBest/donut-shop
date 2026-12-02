package it.onlynelchilling.donutshop.shop;

import java.util.OptionalDouble;
import java.util.regex.Pattern;

public final class LocalizedNumberParser {

    private static final Pattern NON_NUMERIC = Pattern.compile("[^\\d.\\-]");
    private static final int THOUSANDS_GROUP_DIGITS = 3;

    private LocalizedNumberParser() {
    }

    public static OptionalDouble parse(String raw) {
        if (raw == null) {
            return OptionalDouble.empty();
        }

        String working = raw.trim();
        double multiplier = 1.0;

        if (!working.isEmpty()) {
            String upper = working.toUpperCase();
            if (upper.endsWith("KK")) {
                multiplier = 1_000_000d;
                working = working.substring(0, working.length() - 2);
            } else {
                double suffixMultiplier = suffixMultiplier(upper.charAt(upper.length() - 1));
                if (suffixMultiplier != 1.0) {
                    multiplier = suffixMultiplier;
                    working = working.substring(0, working.length() - 1);
                }
            }
        }

        String normalized = NON_NUMERIC.matcher(normalizeSeparators(working, multiplier != 1.0)).replaceAll("");
        if (normalized.isEmpty()) {
            return OptionalDouble.empty();
        }

        try {
            return OptionalDouble.of(Double.parseDouble(normalized) * multiplier);
        } catch (NumberFormatException exception) {
            return OptionalDouble.empty();
        }
    }

    private static double suffixMultiplier(char suffix) {
        return switch (suffix) {
            case 'K' -> 1_000d;
            case 'M' -> 1_000_000d;
            case 'B' -> 1_000_000_000d;
            case 'T' -> 1_000_000_000_000d;
            default -> 1.0;
        };
    }

    private static String normalizeSeparators(String value, boolean hasSuffix) {
        int lastComma = value.lastIndexOf(',');
        int lastDot = value.lastIndexOf('.');
        int commas = count(value, ',');
        int dots = count(value, '.');

        if (commas > 0 && dots > 0) {
            if (lastComma > lastDot) {
                return value.replace(".", "").replace(',', '.');
            }
            return value.replace(",", "");
        }

        if (commas > 0) {
            int digitsAfterComma = value.length() - lastComma - 1;
            boolean thousands = commas > 1 || (!hasSuffix && digitsAfterComma == THOUSANDS_GROUP_DIGITS);
            return thousands ? value.replace(",", "") : value.replace(',', '.');
        }

        if (dots > 1) {
            return value.replace(".", "");
        }

        return value;
    }

    private static int count(String value, char target) {
        int total = 0;
        for (int index = 0; index < value.length(); index++) {
            if (value.charAt(index) == target) {
                total++;
            }
        }
        return total;
    }
}
