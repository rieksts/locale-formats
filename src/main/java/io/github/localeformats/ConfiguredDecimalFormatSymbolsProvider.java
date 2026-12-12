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
        char g = s.groupingSeparator();
        if (g != '\u0000') {
            d.setGroupingSeparator(g);
            setMonetaryGrouping(d, g);
        }
        d.setMinusSign(s.minusSign());

        String code = s.get("currency.code");
        if (!code.isBlank()) {
            try {
                d.setCurrency(Currency.getInstance(code.trim()));
                d.setInternationalCurrencySymbol(code.trim());
            } catch (IllegalArgumentException e) {
                FormatConfig.warn("Unknown currency code '" + code + "' for " + s.locale().toLanguageTag());
            }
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
