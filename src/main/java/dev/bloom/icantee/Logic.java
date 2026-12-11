package dev.bloom.icantee;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Logic {
    private Logic() {}

    public static float clamp(float v, float lo, float hi) { return v < lo ? lo : Math.min(v, hi); }
    public static double clamp(double v, double lo, double hi) { return v < lo ? lo : Math.min(v, hi); }
    public static int clamp(int v, int lo, int hi) { return v < lo ? lo : Math.min(v, hi); }

    public static int parseColor(String s, int def) {
        if (s == null) return def;
        String h = s.trim();
        if (h.startsWith("#")) h = h.substring(1);
        try {
            if (h.length() == 6) return 0xFF000000 | (int) Long.parseLong(h, 16);
            if (h.length() == 8) return (int) Long.parseLong(h, 16);
        } catch (NumberFormatException ignored) { }
        return def;
    }

    public static boolean validColor(String s) { return parseColor(s, 0x12345678) != 0x12345678 || (s != null && s.replace("#", "").equalsIgnoreCase("12345678")); }

    public static String hex(int argb) {
        return (argb >>> 24) == 0xFF ? String.format("#%06X", argb & 0xFFFFFF) : String.format("#%08X", argb);
    }

    public static int withAlpha(int argb, float factor) {
        int a = Math.round(((argb >>> 24) & 0xFF) * clamp(factor, 0f, 1f));
        return (a << 24) | (argb & 0xFFFFFF);
    }

    private static final Pattern BRACKETS = Pattern.compile("\\[[^\\]]*]");
    private static final Pattern NAME = Pattern.compile("^[A-Za-z0-9_]{1,16}$");

    public static String senderOf(String line) {
        int idx = line.indexOf(':');
        if (idx <= 0) return null;
        String head = BRACKETS.matcher(line.substring(0, idx)).replaceAll(" ");
        String[] parts = head.trim().split("\\s+");
        for (int i = parts.length - 1; i >= 0; i--) if (NAME.matcher(parts[i]).matches()) return parts[i];
        return null;
    }

    public static String bodyOf(String line) {
        int idx = line.indexOf(':');
        return idx >= 0 ? line.substring(Math.min(line.length(), idx + 1)).trim() : line;
    }

    public static boolean chatMatches(Pattern p, String line) {
        Matcher m = p.matcher(bodyOf(line));
        return m.find();
    }

    public static String stripFormatting(String s) {
        return s == null ? "" : s.replaceAll("\u00A7.", "").trim();
    }

    public static float visibility(IcanteeConfig.BlinkMode mode, long elapsed, int onMs, int offMs, int durationMs, float pulseMin) {
        int cycle = Math.max(1, onMs + offMs);
        switch (mode) {
            case SOLID: case ALTERNATE: return 1f;
            case FADE_OUT: return clamp(1f - (float) elapsed / Math.max(1, durationMs), 0f, 1f);
            case PULSE: {
                double ph = (elapsed % cycle) / (double) cycle;
                double wave = 0.5 - 0.5 * Math.cos(ph * Math.PI * 2);
                return (float) (pulseMin + (1 - pulseMin) * wave);
            }
            default: return offMs <= 0 || (elapsed % cycle) < onMs ? 1f : 0f;
        }
    }

    public static boolean onPhase(long elapsed, int onMs, int offMs) {
        int cycle = Math.max(1, onMs + offMs);
        return offMs <= 0 || (elapsed % cycle) < onMs;
    }
}
