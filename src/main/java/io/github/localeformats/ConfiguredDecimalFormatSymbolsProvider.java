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
        char g = s.groupingSymbol();
        d.setGroupingSeparator(g);
        d.setMonetaryGroupingSeparator(g);
        d.setMinusSign(s.minusSign());

        String code = s.get("currency.code").trim();
        Currency currency = null;
        if (!code.isEmpty()) {
            try {
                currency = Currency.getInstance(code);
            } catch (IllegalArgumentException ignored) {
                // Unknown codes are dropped, with one warning, when the configuration loads.
            }
        }
        if (currency == null && !s.locale().getCountry().isEmpty()) {
            // ROOT has ISO 4217's "no currency" code (symbol '¤'); use the country's currency instead.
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
}
