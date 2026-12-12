package io.github.localeformats;

import java.util.Currency;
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
        Locale loc;
        try {
            loc = FormatConfig.parseLocaleTag(tag.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid locale '" + tag + "' in " + origin, e);
        }
        if (loc.getLanguage().isEmpty()) {
            throw new IllegalArgumentException("Invalid locale '" + tag + "' in " + origin);
        }
        Map<String, String> v = new TreeMap<>();
        for (String key : p.stringPropertyNames()) {
            if (!key.equals("locale") && !DEFAULTS.containsKey(key)) {
                FormatConfig.warn("Unexpected property key '" + key + "' in " + origin + "; ignored");
            }
        }
        for (String key : DEFAULTS.keySet()) {
            String val = p.getProperty(key);
            if (val != null) v.put(key, val);
        }
        // Properties.load strips leading whitespace, so "datetime.separator= " arrives empty:
        // in a file that means the lone space the writer intended. (A system property keeps
        // its value as given, so an empty one there really means "no separator".)
        if ("".equals(v.get("datetime.separator"))) v.put("datetime.separator", " ");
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

    /**
     * Minus sign; never equal to the decimal separator or to the grouping symbol actually
     * installed. A clashing value falls back to '-', or to U+2212 / U+2010 if '-' clashes too.
     */
    public char minusSign() {
        char d = decimalSeparator(), g = groupingSymbol();
        char m = firstChar(get("number.minus"), '-');
        if (m != d && m != g) return m;
        for (char c : new char[] {'-', '\u2212', '\u2010'}) {
            if (c != d && c != g) return c;
        }
        throw new AssertionError("three candidates cannot all clash with two separators");
    }

    /** Grouping separator; '\0' means no grouping. Never equal to the decimal separator. */
    public char groupingSeparator() {
        char g = parseGrouping(get("number.grouping"));
        return g == decimalSeparator() ? spaceOtherThanDecimal() : g;
    }

    /**
     * The grouping symbol to put in DecimalFormatSymbols. With no grouping, the symbol is still
     * printed by patterns that group (and must never be ROOT's ',', which could equal the decimal
     * separator), so it is a space that differs from the decimal separator.
     */
    char groupingSymbol() {
        char g = groupingSeparator();
        return g == '\u0000' ? spaceOtherThanDecimal() : g;
    }

    private char spaceOtherThanDecimal() {
        return decimalSeparator() == '\u00A0' ? ' ' : '\u00A0';
    }

    /**
     * The date-time separator as a SimpleDateFormat pattern fragment that prints only literal text.
     * A value that already is such a fragment, quoted as SimpleDateFormat requires (e.g. 'T' or
     * ', '), is used as given; anything else is quoted, so letters in it are printed as text.
     * An empty value means no separator.
     */
    String dateTimeSeparatorPattern() {
        String sep = get("datetime.separator");
        if (sep == null || sep.isEmpty()) return "";
        if (sep.indexOf('\'') >= 0 && isLiteralOnlyPattern(sep)) return sep;
        return "'" + sep.replace("'", "''") + "'";
    }

    /** True if the pattern is valid and has no unquoted letters, i.e. prints only literal text. */
    private static boolean isLiteralOnlyPattern(String p) {
        boolean inQuote = false;
        for (int i = 0; i < p.length(); i++) {
            char c = p.charAt(i);
            if (c == '\'') {
                if (i + 1 < p.length() && p.charAt(i + 1) == '\'') { i++; continue; }
                inQuote = !inQuote;
            } else if (!inQuote && isAsciiLetter(c)) {
                return false;
            }
        }
        return !inQuote;
    }

    /**
     * Returns the values without those that would fail later, warning about each, so a bad value
     * falls back to the earlier or default one instead of throwing (or warning on every use):
     * date and time patterns that SimpleDateFormat rejects, and unknown currency codes.
     */
    static Map<String, String> withoutInvalidValues(Map<String, String> values, String origin) {
        Map<String, String> v = new TreeMap<>(values);
        v.entrySet().removeIf(e -> {
            try {
                check(e.getKey(), e.getValue());
                return false;
            } catch (IllegalArgumentException ex) {
                FormatConfig.warn("Invalid value " + e.getKey() + "=" + e.getValue() + " in " + origin
                        + " (" + ex.getMessage() + "); ignored");
                return true;
            }
        });
        return v;
    }

    private static void check(String key, String value) {
        if (key.startsWith("date.") || key.startsWith("time.")) {
            checkPattern(value);
        } else if (key.equals("datetime.separator")) {
            checkDateTimeSeparator(value);
        } else if (key.equals("currency.code") && !value.isBlank()) {
            // Reads only the JDK's currency data, never a locale provider, so it is safe during load.
            Currency.getInstance(value.trim());
        } else if (key.equals("number.decimal") || key.equals("number.minus")) {
            checkSeparator(key, value, false);
        } else if (key.equals("number.grouping")) {
            checkGrouping(value);
        }
    }

    private static void checkDateTimeSeparator(String value) {
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (Character.isSurrogate(c)) {
                throw new IllegalArgumentException("supplementary Unicode characters are not supported");
            }
            checkSupportedSeparatorCharacter(c);
        }
    }

    private static void checkGrouping(String value) {
        switch (value.trim().toLowerCase(Locale.ROOT)) {
            case "nbsp":
            case "narrow-nbsp":
            case "space":
            case "dot":
            case "comma":
            case "apostrophe":
            case "none":
                return;
            default:
                checkSeparator("number.grouping", value, true);
        }
    }

    private static void checkSeparator(String key, String value, boolean whitespaceAllowed) {
        if (value.isEmpty()) return;
        if (value.length() != 1 || Character.isSurrogate(value.charAt(0))) {
            throw new IllegalArgumentException("expected one supported BMP character");
        }
        char separator = value.charAt(0);
        checkSupportedSeparatorCharacter(separator);
        if (!whitespaceAllowed && (Character.isWhitespace(separator) || Character.isSpaceChar(separator))) {
            throw new IllegalArgumentException(key + " cannot be whitespace");
        }
    }

    private static void checkSupportedSeparatorCharacter(char separator) {
        int type = Character.getType(separator);
        if (Character.isISOControl(separator)
                || type == Character.FORMAT
                || type == Character.UNASSIGNED
                || type == Character.PRIVATE_USE
                || type == Character.LINE_SEPARATOR
                || type == Character.PARAGRAPH_SEPARATOR) {
            throw new IllegalArgumentException("unsupported Unicode separator character");
        }
    }

    /** Pattern letters SimpleDateFormat accepts (Java 21). */
    static final String PATTERN_LETTERS = "GyMdkHmsSEDFwWahKzZYuXL";

    /**
     * Applies SimpleDateFormat's syntax rules without constructing one: that would ask the locale
     * providers for a NumberFormat while the configuration is still loading, and recurse.
     */
    static void checkPattern(String p) {
        boolean inQuote = false;
        int xRun = 0;   // consecutive unquoted 'X': SimpleDateFormat allows at most three
        for (int i = 0; i < p.length(); i++) {
            char c = p.charAt(i);
            if (!inQuote && c == 'X') {
                if (++xRun >= 4) throw new IllegalArgumentException("invalid ISO 8601 format: length=4");
                continue;
            }
            xRun = 0;
            if (c == '\'') {
                if (i + 1 < p.length() && p.charAt(i + 1) == '\'') { i++; continue; }
                inQuote = !inQuote;
            } else if (!inQuote && isAsciiLetter(c) && PATTERN_LETTERS.indexOf(c) < 0) {
                throw new IllegalArgumentException("Illegal pattern character '" + c + "'");
            }
        }
        if (inQuote) throw new IllegalArgumentException("Unterminated quote");
    }

    private static boolean isAsciiLetter(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z');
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
