package io.github.localeformats;

import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.text.spi.DateFormatProvider;
import java.util.Locale;

/** Date and time patterns from the configured settings. Month and day names still come from CLDR. */
public class ConfiguredDateFormatProvider extends DateFormatProvider {

    @Override public Locale[] getAvailableLocales() {
        return FormatConfig.settings().keySet().toArray(new Locale[0]);
    }

    @Override public boolean isSupportedLocale(Locale locale) {
        return FormatConfig.find(locale) != null;
    }

    @Override public DateFormat getDateInstance(int style, Locale locale) {
        return new SimpleDateFormat(datePattern(settings(locale), style), locale);
    }

    @Override public DateFormat getTimeInstance(int style, Locale locale) {
        return new SimpleDateFormat(timePattern(settings(locale), style), locale);
    }

    @Override public DateFormat getDateTimeInstance(int dateStyle, int timeStyle, Locale locale) {
        LocaleSettings s = settings(locale);
        return new SimpleDateFormat(datePattern(s, dateStyle) + s.dateTimeSeparatorPattern()
                + timePattern(s, timeStyle), locale);
    }

    private static LocaleSettings settings(Locale locale) {
        if (locale == null) throw new NullPointerException("locale");
        LocaleSettings s = FormatConfig.find(locale);
        if (s == null) throw new IllegalArgumentException("Unsupported locale " + locale);
        return s;
    }

    static String datePattern(LocaleSettings s, int style) {
        return s.get("date." + styleName(style));
    }

    static String timePattern(LocaleSettings s, int style) {
        return s.get("time." + styleName(style));
    }

    private static String styleName(int style) {
        switch (style) {
            case DateFormat.SHORT:  return "short";
            case DateFormat.MEDIUM: return "medium";
            case DateFormat.LONG:   return "long";
            case DateFormat.FULL:   return "full";
            default: throw new IllegalArgumentException("Illegal style " + style);
        }
    }
}
