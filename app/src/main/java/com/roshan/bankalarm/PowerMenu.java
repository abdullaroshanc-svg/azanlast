package com.roshan.bankalarm;

import java.util.Locale;

/** Decides whether a system window is the power-off menu. No Android classes, so it can be tested. */
final class PowerMenu {
    private static final String[] WORDS = {
        "power off", "switch off", "shut down", "restart", "reboot", "പവർ ഓഫ്", "സ്വിച്ച് ഓഫ്", "റീസ്റ്റാർട്ട്", "പുനരാരംഭിക്കുക"
    };

    static boolean matches(String pkg, String cls, String text) {
        String p = low(pkg), c = low(cls), t = low(text);
        if (c.contains("globalaction") || c.contains("shutdown") || c.contains("powermenu")) return true;
        boolean system = p.equals("android") || p.contains("systemui") || p.contains("globalaction") || p.contains("shutdown");
        if (!system) return false;
        for (String w : WORDS) if (t.contains(w)) return true;
        return false;
    }
    private static String low(String s) { return s == null ? "" : s.toLowerCase(Locale.ROOT); }
}
