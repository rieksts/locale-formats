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

    public char minusSign() { return firstChar(get("number.minus"), '-'); }

    /** Grouping separator; '\0' means no grouping. Never equal to the decimal separator. */
    public char groupingSeparator() {
        char g = parseGrouping(get("number.grouping"));
        return g == decimalSeparator() ? '\u00A0' : g;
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
