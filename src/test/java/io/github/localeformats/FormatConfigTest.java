package io.github.localeformats;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Properties;
import org.junit.jupiter.api.Test;

class FormatConfigTest {

    @Test
    void rejectsMalformedTrailingLocaleSubtag() {
        Properties properties = new Properties();
        properties.setProperty("locale", "lv-LV-@@");

        assertThrows(IllegalArgumentException.class,
                () -> LocaleSettings.fromProperties(properties, "test"));
    }

    @Test
    void acceptsOnlyLanguageWithOptionalRegionSubtag() {
        assertEquals("en", FormatConfig.parseLocaleTag("en").toLanguageTag());
        assertEquals("en-US", FormatConfig.parseLocaleTag("en-US").toLanguageTag());
        assertEquals("en-419", FormatConfig.parseLocaleTag("en-419").toLanguageTag());

        for (String tag : new String[] {"sr-Latn-RS", "de-1901", "en-u-ca-gregory"}) {
            assertThrows(IllegalArgumentException.class, () -> FormatConfig.parseLocaleTag(tag), tag);
        }
    }

    @Test
    void rejectsExtlangLocaleTags() {
        assertThrows(IllegalArgumentException.class, () -> FormatConfig.parseLocaleTag("zh-cmn"));
    }

    @Test
    void rejectsGrandfatheredLocaleTags() {
        assertThrows(IllegalArgumentException.class, () -> FormatConfig.parseLocaleTag("i-klingon"));
    }

    @Test
    void rejectsDuplicateLocaleKeyInConfigurationFile() {
        byte[] content = "locale=lv-LV\nlocale=en-LV\n".getBytes(StandardCharsets.UTF_8);

        assertThrows(IllegalArgumentException.class,
                () -> FormatConfig.read(new ByteArrayInputStream(content), "test"));
    }

    @Test
    void ignoresUnexpectedConfigurationKeys() {
        Properties properties = new Properties();
        properties.setProperty("locale", "lv-LV");
        properties.setProperty("date.shrot", "dd/MM/yyyy");

        ByteArrayOutputStream warning = new ByteArrayOutputStream();
        PrintStream originalErr = System.err;
        try (PrintStream capturedErr = new PrintStream(warning, true, StandardCharsets.UTF_8)) {
            System.setErr(capturedErr);
            LocaleSettings settings = LocaleSettings.fromProperties(properties, "test");
            assertFalse(settings.explicitValues().containsKey("date.shrot"));
        } finally {
            System.setErr(originalErr);
        }

        assertTrue(warning.toString(StandardCharsets.UTF_8).contains("Unexpected property key 'date.shrot'"));
    }

    @Test
    void rejectsUnsupportedNumericSeparatorsButAllowsSpaceGrouping() {
        Map<String, String> invalidValues = Map.of(
                "number.decimal", "\uD83D\uDE00",
                "number.minus", "\t",
                "number.grouping", "\u2028");

        Map<String, String> invalid = LocaleSettings.withoutInvalidValues(invalidValues, "test");
        Map<String, String> valid = LocaleSettings.withoutInvalidValues(
                Map.of("number.grouping", " "), "test");

        assertEquals(Map.of(), invalid);
        assertEquals(Map.of("number.grouping", " "), valid);
    }

    @Test
    void rejectsDateTimeSeparatorControlCharacters() {
        assertDateTimeSeparatorRejected("\n");
        assertDateTimeSeparatorRejected("\t");
    }

    @Test
    void rejectsSupplementaryDateTimeSeparatorCharacters() {
        assertDateTimeSeparatorRejected("\uD83D\uDE00");
    }

    @Test
    void rejectsUnsupportedDateTimeSeparatorCharacters() {
        assertDateTimeSeparatorRejected("\u200E");
        assertDateTimeSeparatorRejected("\uE000");
    }

    @Test
    void preservesDateTimeSeparatorSemantics() {
        Properties fileProperties = new Properties();
        fileProperties.setProperty("locale", "lv-LV");
        fileProperties.setProperty("datetime.separator", "");
        LocaleSettings fileSettings = LocaleSettings.fromProperties(fileProperties, "test");
        assertEquals(" ", fileSettings.get("datetime.separator"));
        assertEquals("' '", fileSettings.dateTimeSeparatorPattern());

        Map<String, String> emptySystemProperty = LocaleSettings.withoutInvalidValues(
                Map.of("datetime.separator", ""), "test");
        assertEquals("", new LocaleSettings(FormatConfig.parseLocaleTag("lv-LV"), emptySystemProperty)
                .dateTimeSeparatorPattern());

        Map<String, String> quoted = LocaleSettings.withoutInvalidValues(
                Map.of("datetime.separator", "'T'"), "test");
        assertEquals("'T'", new LocaleSettings(FormatConfig.parseLocaleTag("lv-LV"), quoted)
                .dateTimeSeparatorPattern());

        Map<String, String> ordinaryText = LocaleSettings.withoutInvalidValues(
                Map.of("datetime.separator", "o'clock"), "test");
        assertEquals("'o''clock'", new LocaleSettings(FormatConfig.parseLocaleTag("lv-LV"), ordinaryText)
                .dateTimeSeparatorPattern());

        Map<String, String> unicodeLiteral = LocaleSettings.withoutInvalidValues(
                Map.of("datetime.separator", "\u00B7"), "test");
        assertEquals("'\u00B7'", new LocaleSettings(FormatConfig.parseLocaleTag("lv-LV"), unicodeLiteral)
                .dateTimeSeparatorPattern());
    }

    private static void assertDateTimeSeparatorRejected(String value) {
        Map<String, String> valid = LocaleSettings.withoutInvalidValues(
                Map.of("datetime.separator", value), "test");

        assertFalse(valid.containsKey("datetime.separator"), "unexpectedly accepted separator");
    }
}
