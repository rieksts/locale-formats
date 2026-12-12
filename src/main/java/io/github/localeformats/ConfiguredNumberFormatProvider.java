package io.github.localeformats;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.NumberFormat;
import java.text.spi.NumberFormatProvider;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/**
 * Turns grouping off for locales configured with {@code number.grouping=none}. Grouping is a
 * property of the format, not of the symbols, so DecimalFormatSymbolsProvider alone cannot do it.
 * Other locales are left to CLDR, so their number patterns stay unchanged.
 *
 * <p>The patterns (currency sign placement, percent, compact forms) still come from CLDR for the
 * requested locale. Asking the JDK for that locale would come straight back here, so the
 * formats are requested for a marker locale, e.g. {@code lv-LV-x-lfcldr}: this provider lists it
 * as available, which makes the JDK ask {@link #isSupportedLocale} about it, and then declines
 * it, so the JDK moves on to CLDR. Listing it is required: for a locale it does not list, the JDK
 * only checks whether the locale without extensions is listed, and would choose this provider.
 */
public class ConfiguredNumberFormatProvider extends NumberFormatProvider {

    /** Private-use subtag of the marker locale (at most 8 characters). */
    static final String CLDR_MARKER = "lfcldr";

    @Override public Locale[] getAvailableLocales() {
        List<Locale> locales = new ArrayList<>();
        for (Map.Entry<Locale, LocaleSettings> e : FormatConfig.settings().entrySet()) {
            if (e.getValue().groupingSeparator() != '\u0000') continue;
            locales.add(e.getKey());
            locales.add(cldrLookup(e.getKey()));
        }
        return locales.toArray(new Locale[0]);
    }

    @Override public boolean isSupportedLocale(Locale locale) {
        if (isCldrLookup(locale)) return false;
        LocaleSettings s = FormatConfig.find(locale);
        return s != null && s.groupingSeparator() == '\u0000';
    }

    @Override public NumberFormat getCurrencyInstance(Locale locale) {
        return build(locale, NumberFormat::getCurrencyInstance);
    }

    @Override public NumberFormat getIntegerInstance(Locale locale) {
        return build(locale, NumberFormat::getIntegerInstance);
    }

    @Override public NumberFormat getNumberInstance(Locale locale) {
        return build(locale, NumberFormat::getNumberInstance);
    }

    @Override public NumberFormat getPercentInstance(Locale locale) {
        return build(locale, NumberFormat::getPercentInstance);
    }

    /**
     * CLDR's compact format for the locale. Its symbols already come from this library: CLDR
     * asks DecimalFormatSymbols for the marker locale, which the symbols provider handles.
     */
    @Override public NumberFormat getCompactNumberInstance(Locale locale, NumberFormat.Style style) {
        checkSupported(locale);
        NumberFormat nf = NumberFormat.getCompactNumberInstance(cldrLookup(locale), style);
        nf.setGroupingUsed(false);
        return nf;
    }

    private NumberFormat build(Locale locale, Function<Locale, NumberFormat> factory) {
        checkSupported(locale);
        NumberFormat nf = factory.apply(cldrLookup(locale));
        if (nf instanceof DecimalFormat) {
            ((DecimalFormat) nf).setDecimalFormatSymbols(DecimalFormatSymbols.getInstance(locale));
        }
        nf.setGroupingUsed(false);
        return nf;
    }

    private void checkSupported(Locale locale) {
        if (locale == null) throw new NullPointerException("locale");
        if (!isSupportedLocale(locale)) throw new IllegalArgumentException("Unsupported locale " + locale);
    }

    /**
     * The marker locale for a requested one. It is built from the configured language and country
     * only: it must equal a locale listed by getAvailableLocales exactly (see the class comment).
     */
    static Locale cldrLookup(Locale locale) {
        return new Locale.Builder()
                .setLocale(FormatConfig.languageAndCountry(locale))
                .setExtension(Locale.PRIVATE_USE_EXTENSION, CLDR_MARKER)
                .build();
    }

    private static boolean isCldrLookup(Locale locale) {
        return locale != null && CLDR_MARKER.equals(locale.getExtension(Locale.PRIVATE_USE_EXTENSION));
    }
}
