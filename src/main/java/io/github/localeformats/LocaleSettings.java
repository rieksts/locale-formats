package io.github.localeformats;

import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;

/** Formats for one locale, as read from a properties file. Immutable once built. */
public final class LocaleSettings {

    /** Keys a settings file may contain, with the value used when a key is missing. */
    static final Map<String, String> DEFAULTS = new TreeMap<>();
    static {
        DEFAULTS.put("date.short", "yyyy-MM-dd");
        DEFAULTS.put("date.medium", "yyyy-MM-dd");
        DEFAULTS.put("date.long", "d MMMM yyyy");
        DEFAULTS.put("date.full", "EEEE, d MMMM yyyy");
        DEFAULTS.put("time.short", "HH:mm");
        DEFAULTS.put("time.medium", "HH:mm:ss");
        DEFAULTS.put("time.long", "HH:mm:ss z");
        DEFAULTS.put("time.full", "HH:mm:ss zzzz");
        DEFAULTS.put("datetime.separator", " ");
        DEFAULTS.put("number.decimal", ".");
        DEFAULTS.put("number.grouping", "nbsp");
        DEFAULTS.put("number.minus", "-");
        DEFAULTS.put("currency.code", "");
        DEFAULTS.put("currency.symbol", "");
    }

    private final Locale locale;
    private final Map<String, String> values;

    LocaleSettings(Locale locale, Map<String, String> values) {
        this.locale = locale;
        this.values = new TreeMap<>(values);
    }

    /** Builds settings from a properties file; key "locale" holds a BCP 47 tag such as lv-LV. */
    static LocaleSettings fromProperties(Properties p, String origin) {
        String tag = p.getProperty("locale");
        if (tag == null || tag.isBlank()) {
            throw new IllegalArgumentException("Missing 'locale' key in " + origin);
        }
        Locale loc = Locale.forLanguageTag(tag.trim());
        if (loc.getLanguage().isEmpty()) {
            throw new IllegalArgumentException("Invalid locale '" + tag + "' in " + origin);
        }
        Map<String, String> v = new TreeMap<>();
        for (String key : DEFAULTS.keySet()) {
            String val = p.getProperty(key);
            if (val != null) v.put(key, val);
        }
        return new LocaleSettings(loc, v);
    }

    /** Returns a copy with the given values laid over this one. */
    LocaleSettings with(Map<String, String> overrides) {
        Map<String, String> v = new TreeMap<>(values);
        v.putAll(overrides);
        return new LocaleSettings(locale, v);
    }

    public Locale locale() { return locale; }

    public String get(String key) {
        String v = values.get(key);
        return v != null ? v : DEFAULTS.get(key);
    }

    public char decimalSeparator() { return firstChar(get("number.decimal"), '.'); }

    /** Minus sign; never equal to the decimal or grouping separator. */
    public char minusSign() {
        char m = firstChar(get("number.minus"), '-');
        return (m == decimalSeparator() || m == groupingSeparator()) ? '-' : m;
    }

    /** Grouping separator; '\0' means no grouping. Never equal to the decimal separator. */
    public char groupingSeparator() {
        char g = parseGrouping(get("number.grouping"));
        return g == decimalSeparator() ? '\u00A0' : g;
    }

    /**
     * The date-time separator as a quoted SimpleDateFormat literal, so letters in it are printed
     * as text. An empty value (Properties.load strips a lone space) means the default, one space.
     */
    String dateTimeSeparatorPattern() {
        String sep = get("datetime.separator");
        if (sep == null || sep.isEmpty()) sep = DEFAULTS.get("datetime.separator");
        return "'" + sep.replace("'", "''") + "'";
    }

    /**
     * Returns the values without date and time patterns that SimpleDateFormat rejects, warning
     * about each, so a bad pattern falls back to the earlier or default one instead of throwing.
     */
    static Map<String, String> withoutInvalidPatterns(Map<String, String> values, String origin) {
        Map<String, String> v = new TreeMap<>(values);
        v.entrySet().removeIf(e -> {
            if (!e.getKey().startsWith("date.") && !e.getKey().startsWith("time.")) return false;
            try {
                checkPattern(e.getValue());
                return false;
            } catch (IllegalArgumentException ex) {
                FormatConfig.warn("Invalid pattern " + e.getKey() + "=" + e.getValue() + " in " + origin
                        + " (" + ex.getMessage() + "); ignored");
                return true;
            }
        });
        return v;
    }

    /** Pattern letters SimpleDateFormat accepts (Java 11 and later). */
    private static final String PATTERN_LETTERS = "GyMdkHmsSEDFwWahKzZYuXL";

    /**
     * Applies SimpleDateFormat's syntax rules without constructing one: that would ask the locale
     * providers for a NumberFormat while the configuration is still loading, and recurse.
     */
    static void checkPattern(String p) {
        boolean inQuote = false;
        for (int i = 0; i < p.length(); i++) {
            char c = p.charAt(i);
            if (c == '\'') {
                if (i + 1 < p.length() && p.charAt(i + 1) == '\'') { i++; continue; }
                inQuote = !inQuote;
            } else if (!inQuote && ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z'))
                    && PATTERN_LETTERS.indexOf(c) < 0) {
                throw new IllegalArgumentException("Illegal pattern character '" + c + "'");
            }
        }
        if (inQuote) throw new IllegalArgumentException("Unterminated quote");
    }

    /** Only the keys that were set explicitly. */
    Map<String, String> explicitValues() {
        return new TreeMap<>(values);
    }

    /** Effective values, defaults included, for diagnostics. */
    public Map<String, String> effectiveValues() {
        Map<String, String> m = new TreeMap<>(DEFAULTS);
        m.putAll(values);
        return m;
    }

    static char parseGrouping(String s) {
        switch (s.trim().toLowerCase(Locale.ROOT)) {
            case "nbsp": return '\u00A0';
            case "narrow-nbsp": return '\u202F';
            case "space": return ' ';
            case "dot": return '.';
            case "comma": return ',';
            case "apostrophe": return '\'';
            case "none": return '\u0000';
            default: return s.isEmpty() ? '\u00A0' : s.charAt(0);
        }
    }

    private static char firstChar(String s, char fallback) {
        return (s == null || s.isEmpty()) ? fallback : s.charAt(0);
    }
}
