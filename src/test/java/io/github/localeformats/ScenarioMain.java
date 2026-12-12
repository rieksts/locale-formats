package io.github.localeformats;

import java.text.DateFormat;
import java.text.NumberFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * One test scenario per JVM, started by LocaleFormatsTest. The locale providers and
 * the configuration are read once at JVM startup, so each scenario needs a fresh JVM.
 */
public final class ScenarioMain {
    private static final Locale LV = Locale.forLanguageTag("lv-LV");
    private static final String NBSP = "\u00A0";
    private static int failures;

    public static void main(String[] args) throws Exception {
        String scenario = args.length > 0 ? args[0] : "preset";
        switch (scenario) {
            case "preset":
                eq("short date", "31.12.2026", shortDate(LV));
                eq("medium date", "31.12.2026", DateFormat.getDateInstance(DateFormat.MEDIUM, LV).format(date()));
                eq("date+time", "31.12.2026 14:30",
                        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, LV).format(date()));
                eq("number", "-1" + NBSP + "234" + NBSP + "567,89", number(LV));
                eq("parse date", "2026-12-31", parsed(DateFormat.getDateInstance(DateFormat.SHORT, LV).parse("31.12.2026")));
                eq("parse number", "1234.56", NumberFormat.getNumberInstance(LV).parse("1234,56").toString());
                eq("currency", "1" + NBSP + "234,50" + NBSP + "\u20AC", NumberFormat.getCurrencyInstance(LV).format(1234.5));
                eq("other locale untouched", "31.12.26", shortDate(Locale.GERMANY));
                break;
            case "decimal-dot":
                eq("number", "-1" + NBSP + "234" + NBSP + "567.89", number(LV));
                eq("parse number", "1234.56", NumberFormat.getNumberInstance(LV).parse("1234.56").toString());
                eq("short date kept from preset", "31.12.2026", shortDate(LV));
                break;
            case "external-file":
                eq("short date from file", "2026-12-31", shortDate(LV));
                eq("number from file", "-1 234 567.89", number(LV));
                eq("long date kept from preset", "2026. gada 31. decembris",
                        DateFormat.getDateInstance(DateFormat.LONG, LV).format(date()));
                break;
            case "restricted":
                eq("lv-LV not active, CLDR used", "31.12.26", shortDate(LV));
                break;
            case "separator-clash":
                eq("grouping falls back to nbsp", "-1" + NBSP + "234" + NBSP + "567.89", number(LV));
                break;
            case "new-locale":
                Locale enLv = Locale.forLanguageTag("en-LV");
                eq("new locale from system properties", "31/12/2026", shortDate(enLv));
                break;
            case "invalid-tag":
                eq("ROOT untouched", "1,234.5", NumberFormat.getNumberInstance(Locale.ROOT).format(1234.5));
                eq("lv-LV still from preset", "-1" + NBSP + "234" + NBSP + "567,89", number(LV));
                break;
            case "bad-config-path":
                eq("preset still active", "31.12.2026", shortDate(LV));
                break;
            case "grouping-none":
                eq("number without grouping", "-1234567,89", number(LV));
                eq("currency without grouping", "1234,50" + NBSP + "€", NumberFormat.getCurrencyInstance(LV).format(1234.5));
                eq("parse number", "1234.56", NumberFormat.getNumberInstance(LV).parse("1234,56").toString());
                break;
            case "default-currency":
                Locale deAt = Locale.forLanguageTag("de-AT");
                String cur = NumberFormat.getCurrencyInstance(deAt).format(1234.5);
                eq("currency is EUR", "true", String.valueOf(cur.contains("€") && !cur.contains("¤")));
                break;
            case "bad-pattern":
                eq("invalid pattern ignored", "31.12.2026", shortDate(LV));
                eq("separator is literal", "31.12.2026T14:30",
                        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, LV).format(date()));
                break;
            case "script-locale":
                eq("lv-LV not overwritten by lv-Latn-LV", "31.12.2026", shortDate(LV));
                break;
            case "minus-clash":
                eq("minus falls back to '-'", "-1" + NBSP + "234" + NBSP + "567,89", number(LV));
                break;
            default:
                throw new IllegalArgumentException("Unknown scenario " + scenario);
        }
        System.out.println(failures == 0 ? "PASS " + scenario : "FAIL " + scenario + " (" + failures + ")");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static Date date() {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(2026, Calendar.DECEMBER, 31, 14, 30, 5);
        return c.getTime();
    }

    private static String shortDate(Locale l) {
        return DateFormat.getDateInstance(DateFormat.SHORT, l).format(date());
    }

    private static String number(Locale l) {
        NumberFormat nf = NumberFormat.getNumberInstance(l);
        nf.setMinimumFractionDigits(2);
        nf.setMaximumFractionDigits(2);
        return nf.format(-1234567.891);
    }

    private static String parsed(Date d) {
        Calendar c = Calendar.getInstance();
        c.setTime(d);
        return String.format("%04d-%02d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
    }

    private static void eq(String what, String expected, String actual) {
        if (expected.equals(actual)) {
            System.out.println("  ok   " + what + ": " + Main.visible(actual));
        } else {
            failures++;
            System.out.println("  FAIL " + what + ": expected [" + Main.visible(expected) + "] got [" + Main.visible(actual) + "]");
        }
    }
}
