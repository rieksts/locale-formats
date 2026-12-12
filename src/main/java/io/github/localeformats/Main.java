package io.github.localeformats;

import java.text.DateFormat;
import java.text.NumberFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/**
 * Diagnostics: {@code java -Djava.locale.providers=SPI,CLDR -jar locale-formats.jar [tag ...]}
 * prints the active configuration and how this JVM now formats dates and numbers.
 */
public final class Main {
    private Main() {}

    public static void main(String[] args) {
        String providers = System.getProperty("java.locale.providers", "(default)");
        System.out.println("locale-formats diagnostics");
        System.out.println("java.version          = " + System.getProperty("java.version"));
        System.out.println("java.locale.providers = " + providers);
        if (!providers.toUpperCase(Locale.ROOT).startsWith("SPI")) {
            System.out.println("WARNING: start Java with -Djava.locale.providers=SPI,CLDR or these settings are ignored.");
        }
        System.out.println("default locale (FORMAT)  = "
                + Locale.getDefault(Locale.Category.FORMAT).toLanguageTag());
        System.out.println("default locale (DISPLAY) = "
                + Locale.getDefault(Locale.Category.DISPLAY).toLanguageTag());
        System.out.println("effective timezone       = " + TimeZone.getDefault().getID());
        System.out.println("java.class.path          = " + System.getProperty("java.class.path"));
        System.out.println();
        System.out.println("Sources:");
        for (String s : FormatConfig.sources()) System.out.println("  " + s);

        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(2026, Calendar.DECEMBER, 31, 14, 30, 5);
        Date d = c.getTime();

        for (Map.Entry<Locale, LocaleSettings> e : FormatConfig.settings().entrySet()) {
            if (args.length > 0 && !matches(e.getKey(), args)) continue;
            Locale loc = e.getKey();
            System.out.println();
            System.out.println("== " + loc.toLanguageTag() + " ==");
            for (Map.Entry<String, String> kv : e.getValue().effectiveValues().entrySet()) {
                System.out.printf("  %-20s [%s]%n", kv.getKey(), visible(kv.getValue()));
            }
            System.out.println("  -- formatted by this JVM --");
            System.out.println("  short date        " + DateFormat.getDateInstance(DateFormat.SHORT, loc).format(d));
            System.out.println("  medium date       " + DateFormat.getDateInstance(DateFormat.MEDIUM, loc).format(d));
            System.out.println("  long date         " + DateFormat.getDateInstance(DateFormat.LONG, loc).format(d));
            System.out.println("  short date+time   "
                    + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, loc).format(d));
            NumberFormat nf = NumberFormat.getNumberInstance(loc);
            nf.setMinimumFractionDigits(2);
            nf.setMaximumFractionDigits(2);
            System.out.println("  number            " + visible(nf.format(-1234567.891)));
            System.out.println("  currency          " + visible(NumberFormat.getCurrencyInstance(loc).format(1234.5)));
        }
    }

    private static boolean matches(Locale l, String[] tags) {
        for (String t : tags) if (Locale.forLanguageTag(t).equals(l)) return true;
        return false;
    }

    /** Shows invisible separators so admins can see them. */
    static String visible(String s) {
        return s.replace("\u00A0", "\u2423").replace("\u202F", "\u2423");
    }
}
