package dev.bloom.autoterms.terminal;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public enum TerminalType {

    NUMBERS("^Click in order!$", 36),

    PANES("^Correct all the panes!$", 45),

    RUBIX("^Change all to same color!$", 45),

    STARTS_WITH("^What starts with: '(.+?)'\\?$", 45),

    SELECT_ALL("^Select all the (.+?) items!$", 54),

    MELODY("^Click the button on time!$", 54);

    private static final Pattern LEGACY = Pattern.compile("(?i)\u00a7[0-9A-FK-OR]");

    private final Pattern pattern;
    private final int windowSize;

    TerminalType(String regex, int windowSize) {
        this.pattern = Pattern.compile(regex);
        this.windowSize = windowSize;
    }

    public int windowSize() {
        return windowSize;
    }

    public static TerminalType identify(String rawTitle) {
        if (rawTitle == null) {
            return null;
        }
        String title = strip(rawTitle);
        for (TerminalType type : values()) {
            if (type.pattern.matcher(title).matches()) {
                return type;
            }
        }
        return null;
    }

    public String capture(String rawTitle) {
        if (rawTitle == null) {
            return null;
        }
        Matcher matcher = pattern.matcher(strip(rawTitle));
        if (!matcher.matches() || matcher.groupCount() < 1) {
            return null;
        }
        String group = matcher.group(1);
        return group == null ? null : group.toLowerCase(Locale.ROOT);
    }

    public static String strip(String text) {
        return LEGACY.matcher(text).replaceAll("");
    }
}
