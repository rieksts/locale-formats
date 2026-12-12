package io.github.localeformats;

import java.text.DecimalFormatSymbols;
import java.text.spi.DecimalFormatSymbolsProvider;
import java.util.Currency;
import java.util.Locale;

/** Decimal, grouping, minus and currency symbols from the configured settings. */
public class ConfiguredDecimalFormatSymbolsProvider extends DecimalFormatSymbolsProvider {

    @Override public Locale[] getAvailableLocales() {
        return FormatConfig.settings().keySet().toArray(new Locale[0]);
    }

    @Override public boolean isSupportedLocale(Locale locale) {
        return FormatConfig.find(locale) != null;
    }

    @Override public DecimalFormatSymbols getInstance(Locale locale) {
        if (locale == null) throw new NullPointerException("locale");
        LocaleSettings s = FormatConfig.find(locale);
        if (s == null) throw new IllegalArgumentException("Unsupported locale " + locale);

        // Start from ROOT, never from the requested locale: that would call back into this provider.
        DecimalFormatSymbols d = DecimalFormatSymbols.getInstance(Locale.ROOT);
        d.setDecimalSeparator(s.decimalSeparator());
        d.setMonetaryDecimalSeparator(s.decimalSeparator());
        // "none" is applied by ConfiguredNumberFormatProvider, which turns grouping off on the format.
        // The symbol still must not be ROOT's ',' (it could equal the decimal separator).
        char g = s.groupingSeparator();
        if (g == '\u0000') g = s.decimalSeparator() == ' ' ? ' ' : ' ';
        d.setGroupingSeparator(g);
        setMonetaryGrouping(d, g);
        d.setMinusSign(s.minusSign());

        String code = s.get("currency.code").trim();
        Currency currency = null;
        if (!code.isEmpty()) {
            try {
                currency = Currency.getInstance(code);
            } catch (IllegalArgumentException e) {
                FormatConfig.warn("Unknown currency code '" + code + "' for " + s.locale().toLanguageTag());
            }
        }
        if (currency == null && !s.locale().getCountry().isEmpty()) {
            // ROOT's currency is XXX ('¤'); use the country's currency instead.
            try {
                currency = Currency.getInstance(s.locale());
            } catch (IllegalArgumentException ignored) {
                // No ISO 3166 country with a currency: keep ROOT's.
            }
        }
        if (currency != null) {
            d.setCurrency(currency);
            d.setInternationalCurrencySymbol(currency.getCurrencyCode());
            d.setCurrencySymbol(currency.getSymbol(s.locale()));
        }
        String symbol = s.get("currency.symbol");
        if (!symbol.isBlank()) d.setCurrencySymbol(symbol);
        return d;
    }

    /** Java 15+ keeps a separate monetary grouping separator. */
    private static void setMonetaryGrouping(DecimalFormatSymbols d, char g) {
        try {
            DecimalFormatSymbols.class.getMethod("setMonetaryGroupingSeparator", char.class).invoke(d, g);
        } catch (ReflectiveOperationException ignored) {
            // Java 11-14: monetary grouping follows the grouping separator.
        }
    }
}
