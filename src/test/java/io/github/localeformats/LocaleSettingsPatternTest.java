package io.github.localeformats;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.text.SimpleDateFormat;
import java.util.Locale;
import org.junit.jupiter.api.Test;

class LocaleSettingsPatternTest {
    @Test
    void acceptsEverySupportedSimpleDateFormatPatternLetter() {
        for (char letter : LocaleSettings.PATTERN_LETTERS.toCharArray()) {
            assertValidPattern(String.valueOf(letter));
        }
    }

    @Test
    void acceptsQuotedTextAndEscapedApostrophes() {
        assertValidPattern("yyyy 'at' HH:mm");
        assertValidPattern("yyyy 'o''clock'");
        assertValidPattern("yyyy '' MM");
    }

    @Test
    void acceptsTimeZoneAndWeekBasedYearPatterns() {
        assertValidPattern("yyyy-MM-dd HH:mm z");
        assertValidPattern("yyyy-MM-dd HH:mm Z");
        assertValidPattern("yyyy-MM-dd HH:mm XXX");
        assertValidPattern("YYYY-'W'ww-u 'at' HH:mm:ss.SSS XXX");
    }

    @Test
    void rejectsMalformedPatternsLikeSimpleDateFormat() {
        for (String pattern : new String[] {"yyyy-Q", "yyyy-MM-dd'T", "yyyy-MM-dd HH:mm XXXX"}) {
            assertThrows(IllegalArgumentException.class, () -> LocaleSettings.checkPattern(pattern), pattern);
            assertThrows(IllegalArgumentException.class,
                    () -> new SimpleDateFormat(pattern, Locale.ROOT), pattern);
        }
    }

    private static void assertValidPattern(String pattern) {
        assertDoesNotThrow(() -> LocaleSettings.checkPattern(pattern), pattern);
        assertDoesNotThrow(() -> new SimpleDateFormat(pattern, Locale.ROOT), pattern);
    }
}
