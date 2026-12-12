package io.github.localeformats;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.NumberFormat;
import java.text.spi.NumberFormatProvider;
import java.util.Locale;
import java.util.function.Function;

/**
 * Turns grouping off for locales configured with {@code number.grouping=none}. Grouping is a
 * property of the format, not of the symbols, so DecimalFormatSymbolsProvider alone cannot do it.
 * Other locales are left to CLDR, so their number patterns stay unchanged.
 */
public class ConfiguredNumberFormatProvider extends NumberFormatProvider {

    @Override public Locale[] getAvailableLocales() {
        return FormatConfig.settings().entrySet().stream()
                .filter(e -> e.getValue().groupingSeparator() == '\u0000')
                .map(e -> e.getKey())
                .toArray(Locale[]::new);
    }

    @Override public boolean isSupportedLocale(Locale locale) {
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

    private static NumberFormat build(Locale locale, Function<Locale, NumberFormat> factory) {
        if (locale == null) throw new NullPointerException("locale");
        if (!new ConfiguredNumberFormatProvider().isSupportedLocale(locale)) {
            throw new IllegalArgumentException("Unsupported locale " + locale);
        }
        NumberFormat nf = factory.apply(patternSource(locale));
        if (nf instanceof DecimalFormat) {
            ((DecimalFormat) nf).setDecimalFormatSymbols(DecimalFormatSymbols.getInstance(locale));
        }
        nf.setGroupingUsed(false);
        return nf;
    }

    /**
     * A locale this library does not handle, whose CLDR patterns (currency sign placement, percent)
     * stand in for the requested one. Asking for the requested locale itself would come back here:
     * the JDK maps variants and extensions back to it. CLDR number patterns rarely differ by country,
     * so the bare language is used; if that is configured too, ROOT.
     */
    private static Locale patternSource(Locale locale) {
        Locale language = new Locale(locale.getLanguage());
        return FormatConfig.find(language) == null ? language : Locale.ROOT;
    }
}
