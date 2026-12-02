package it.onlynelchilling.donutshop.text;

public final class LegacyToMiniMessageConverter {

    private static final String ESCAPED_LESS_THAN = "\\<";
    private static final int BUNGEE_HEX_LENGTH = 14;
    private static final int AMPERSAND_HEX_LENGTH = 8;

    private LegacyToMiniMessageConverter() {
    }

    public static String convert(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }

        int length = text.length();
        StringBuilder output = new StringBuilder(length + 16);
        int index = 0;

        while (index < length) {
            char current = text.charAt(index);

            if (current == '\\' && index + 1 < length) {
                index = appendEscape(text, index, output);
            } else if (current == '<') {
                index = appendTagOrEscapedLessThan(text, index, output);
            } else if (isCodePrefix(current) && index + 1 < length) {
                index = appendLegacyCode(text, index, output);
            } else {
                output.append(current);
                index++;
            }
        }

        return output.toString();
    }

    private static int appendEscape(String text, int index, StringBuilder output) {
        char escaped = text.charAt(index + 1);
        if (isCodePrefix(escaped)) {
            output.append(escaped);
            return index + 2;
        }
        if (escaped == '<') {
            output.append(ESCAPED_LESS_THAN);
            return index + 2;
        }
        output.append('\\');
        return index + 1;
    }

    private static int appendTagOrEscapedLessThan(String text, int index, StringBuilder output) {
        int tagEnd = findTagEnd(text, index);
        if (tagEnd < 0) {
            output.append(ESCAPED_LESS_THAN);
            return index + 1;
        }
        output.append(text, index, tagEnd + 1);
        return tagEnd + 1;
    }

    private static int appendLegacyCode(String text, int index, StringBuilder output) {
        char code = text.charAt(index + 1);

        if (code == '#' && hasHexRun(text, index + 2, 6)) {
            appendColorTag(output, "<#" + text.substring(index + 2, index + 8) + ">", true);
            return index + AMPERSAND_HEX_LENGTH;
        }

        if ((code == 'x' || code == 'X') && isBungeeHex(text, index)) {
            appendColorTag(output, "<#" + readBungeeHex(text, index) + ">", true);
            return index + BUNGEE_HEX_LENGTH;
        }

        char lowered = Character.toLowerCase(code);
        String colorTag = colorTag(lowered);
        if (colorTag != null) {
            appendColorTag(output, colorTag, false);
            return index + 2;
        }

        String decorationTag = decorationTag(lowered);
        if (decorationTag != null) {
            output.append(decorationTag);
            return index + 2;
        }

        if (lowered == 'r') {
            output.append("<reset>");
            return index + 2;
        }

        output.append(text.charAt(index));
        return index + 1;
    }

    private static void appendColorTag(StringBuilder output, String tag, boolean forceReset) {
        if (forceReset || output.length() > 0) {
            output.append("<reset>");
        }
        output.append(tag);
    }

    private static boolean isCodePrefix(char value) {
        return value == '&' || value == '§';
    }

    private static boolean hasHexRun(String text, int start, int count) {
        if (start + count > text.length()) {
            return false;
        }
        for (int offset = 0; offset < count; offset++) {
            if (!isHexDigit(text.charAt(start + offset))) {
                return false;
            }
        }
        return true;
    }

    private static boolean isBungeeHex(String text, int index) {
        if (index + BUNGEE_HEX_LENGTH > text.length()) {
            return false;
        }
        for (int pair = 0; pair < 6; pair++) {
            int position = index + 2 + pair * 2;
            if (!isCodePrefix(text.charAt(position)) || !isHexDigit(text.charAt(position + 1))) {
                return false;
            }
        }
        return true;
    }

    private static String readBungeeHex(String text, int index) {
        StringBuilder hex = new StringBuilder(6);
        for (int pair = 0; pair < 6; pair++) {
            hex.append(text.charAt(index + 3 + pair * 2));
        }
        return hex.toString();
    }

    private static boolean isHexDigit(char value) {
        return (value >= '0' && value <= '9') || (value >= 'a' && value <= 'f') || (value >= 'A' && value <= 'F');
    }

    private static int findTagEnd(String text, int start) {
        int length = text.length();
        if (start + 1 >= length) {
            return -1;
        }

        char first = text.charAt(start + 1);
        if (!Character.isLetter(first) && first != '/' && first != '#' && first != '!' && first != '?') {
            return -1;
        }

        char openQuote = 0;
        for (int position = start + 1; position < length; position++) {
            char value = text.charAt(position);
            if (openQuote != 0) {
                if (value == openQuote && text.charAt(position - 1) != '\\') {
                    openQuote = 0;
                }
            } else if (value == '\'' || value == '"') {
                openQuote = value;
            } else if (value == '>') {
                return position;
            } else if (value == '<') {
                return -1;
            }
        }
        return -1;
    }

    private static String colorTag(char code) {
        return switch (code) {
            case '0' -> "<black>";
            case '1' -> "<dark_blue>";
            case '2' -> "<dark_green>";
            case '3' -> "<dark_aqua>";
            case '4' -> "<dark_red>";
            case '5' -> "<dark_purple>";
            case '6' -> "<gold>";
            case '7' -> "<gray>";
            case '8' -> "<dark_gray>";
            case '9' -> "<blue>";
            case 'a' -> "<green>";
            case 'b' -> "<aqua>";
            case 'c' -> "<red>";
            case 'd' -> "<light_purple>";
            case 'e' -> "<yellow>";
            case 'f' -> "<white>";
            default -> null;
        };
    }

    private static String decorationTag(char code) {
        return switch (code) {
            case 'l' -> "<bold>";
            case 'o' -> "<italic>";
            case 'n' -> "<underlined>";
            case 'm' -> "<strikethrough>";
            case 'k' -> "<obfuscated>";
            default -> null;
        };
    }
}
