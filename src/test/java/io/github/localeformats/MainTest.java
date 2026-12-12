package io.github.localeformats;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.TimeZone;
import org.junit.jupiter.api.Test;

class MainTest {

    @Test
    void printsRuntimeLocaleTimezoneAndClasspathDiagnostics() {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        try (PrintStream capturedOut = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setOut(capturedOut);
            Main.main(new String[] {"not-configured"});
        } finally {
            System.setOut(originalOut);
        }

        String diagnostics = output.toString(StandardCharsets.UTF_8);
        assertTrue(diagnostics.contains("default locale (FORMAT)  = "
                + Locale.getDefault(Locale.Category.FORMAT).toLanguageTag()));
        assertTrue(diagnostics.contains("default locale (DISPLAY) = "
                + Locale.getDefault(Locale.Category.DISPLAY).toLanguageTag()));
        assertTrue(diagnostics.contains("effective timezone       = " + TimeZone.getDefault().getID()));
        assertTrue(diagnostics.contains("java.class.path          = " + System.getProperty("java.class.path")));
    }
}
