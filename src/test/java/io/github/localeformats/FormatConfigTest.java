package io.github.localeformats;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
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

        LocaleSettings settings = LocaleSettings.fromProperties(properties, "test");

        assertFalse(settings.explicitValues().containsKey("date.shrot"));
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
}
