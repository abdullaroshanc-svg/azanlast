package com.roshan.bankalarm;

/** Ticks off the parts of the adhan as they appear in recognised Arabic text. */
final class AdhanMatcher {
    static final int NEEDED = 4;
    static final String[] LABELS = {
        "അല്ലാഹു അക്ബർ", "അശ്ഹദു അൻ ലാ ഇലാഹ ഇല്ലല്ലാഹ്", "മുഹമ്മദ റസൂലുല്ലാഹ്",
        "ഹയ്യ അലസ്സ്വലാഹ്", "ഹയ്യ അലൽ ഫലാഹ്"
    };
    final boolean[] heard = new boolean[LABELS.length];

    static String normalize(String s) {
        return s.replaceAll("[\\u064B-\\u065F\\u0670\\u0640]", "")
                .replaceAll("[أإآٱ]", "ا").replace('ى', 'ي').replace('ة', 'ه')
                .replaceAll("\\s+", " ").trim();
    }

    /** Returns true if something new was heard. */
    boolean feed(String raw) {
        String s = normalize(raw);
        int before = count();
        heard[0] |= s.contains("اكبر");
        heard[1] |= s.contains("لا اله الا") || s.contains("اله الا الله");
        heard[2] |= s.contains("محمد") || s.contains("رسول الله");
        heard[3] |= s.contains("الصلاه") || s.contains("الصلاح");
        heard[4] |= s.contains("الفلاح");
        return count() > before;
    }

    int count() { int n = 0; for (boolean b : heard) if (b) n++; return n; }
    boolean done() { return count() >= NEEDED; }
}
