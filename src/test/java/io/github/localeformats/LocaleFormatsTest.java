package io.github.localeformats;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Each scenario runs {@link ScenarioMain} in a fresh JVM, because Java reads
 * {@code java.locale.providers} and this library reads its configuration once per JVM.
 */
class LocaleFormatsTest {

    @Test
    void bundledLatvianPreset() throws Exception {
        runScenario("preset");
    }

    @Test
    void decimalDotFromSystemProperty() throws Exception {
        runScenario("decimal-dot", "-Dlocaleformats.lv-LV.number.decimal=.");
    }

    @Test
    void externalConfigFileOverridesSingleKeys() throws Exception {
        String file = Paths.get("examples", "company-overrides.properties").toAbsolutePath().toString();
        runScenario("external-file", "-Dlocaleformats.config=" + file);
    }

    @Test
    void sameLocaleInDifferentConfigFilesRemainsAValidOverride(@TempDir Path dir) throws Exception {
        Path first = dir.resolve("first.properties");
        Files.write(first, Arrays.asList(
                "locale=lv-LV",
                "date.short=dd.MM.yyyy",
                "date.long=yyyy/MM/dd"), StandardCharsets.UTF_8);
        Path second = dir.resolve("second.properties");
        Files.write(second, Arrays.asList(
                "locale=lv-LV",
                "date.short=dd-MM-yyyy"), StandardCharsets.UTF_8);

        runScenario("multi-file-overrides", "-Dlocaleformats.config=" + first + "," + second);
    }

    @Test
    void restrictedLocalesFallBackToCldr() throws Exception {
        runScenario("restricted", "-Dlocaleformats.locales=xx-XX");
    }

    @Test
    void groupingNeverEqualsDecimalSeparator() throws Exception {
        runScenario("separator-clash",
                "-Dlocaleformats.lv-LV.number.decimal=.", "-Dlocaleformats.lv-LV.number.grouping=dot");
    }

    @Test
    void newLocaleFromSystemPropertiesOnly() throws Exception {
        runScenario("new-locale", "-Dlocaleformats.en-LV.date.short=dd/MM/yyyy");
    }

    @Test
    void invalidTagInOverrideDoesNotTakeOverRoot() throws Exception {
        runScenario("invalid-tag", "-Dlocaleformats.lv_LV.number.decimal=.");
    }

    @Test
    void malformedConfigPathOnlyWarns() throws Exception {
        // Invalid on Windows (InvalidPathException), merely missing elsewhere (IOException).
        runScenario("bad-config-path", "-Dlocaleformats.config=a*b?.properties");
    }

    @Test
    void groupingNoneTurnsGroupingOff() throws Exception {
        runScenario("grouping-none", "-Dlocaleformats.lv-LV.number.grouping=none");
    }

    @Test
    void currencyDefaultsToCountryCurrency() throws Exception {
        runScenario("default-currency", "-Dlocaleformats.de-AT.date.short=dd.MM.yyyy");
    }

    @Test
    void invalidPatternIsIgnoredAndSeparatorIsLiteral() throws Exception {
        runScenario("bad-pattern",
                "-Dlocaleformats.lv-LV.date.short=dd.MM.yyyy T", "-Dlocaleformats.lv-LV.datetime.separator=T");
    }

    @Test
    void localeWithScriptIsRejected(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("lv-Latn-LV.properties");
        Files.write(file, Arrays.asList("locale=lv-Latn-LV", "date.short=yyyy/MM/dd"), StandardCharsets.UTF_8);
        runScenario("script-locale", "-Dlocaleformats.config=" + file);
    }

    @Test
    void minusNeverEqualsDecimalSeparator() throws Exception {
        runScenario("minus-clash", "-Dlocaleformats.lv-LV.number.minus=,");
    }

    @Test
    void groupingNoneSupportsCompactFormats() throws Exception {
        runScenario("grouping-none-compact", "-Dlocaleformats.lv-LV.number.grouping=none");
    }

    @Test
    void groupingNoneKeepsCountrySpecificPatterns() throws Exception {
        runScenario("grouping-none-country-pattern", "-Dlocaleformats.pt-PT.number.grouping=none");
    }

    @Test
    void groupingNoneWithBareLanguageConfiguredToo() throws Exception {
        runScenario("grouping-none-language-configured",
                "-Dlocaleformats.lv.number.grouping=none", "-Dlocaleformats.lv-LV.number.grouping=none");
    }

    @Test
    void alreadyQuotedSeparatorIsUsedAsGiven() throws Exception {
        runScenario("quoted-separator", "-Dlocaleformats.lv-LV.datetime.separator='T'");
    }

    @Test
    void emptySeparatorFromSystemPropertyMeansNone() throws Exception {
        runScenario("empty-separator", "-Dlocaleformats.lv-LV.datetime.separator=");
    }

    @Test
    void isoZoneRunOfFourIsRejected() throws Exception {
        String out = runScenario("bad-iso-zone", "-Dlocaleformats.lv-LV.time.short=HH:mm XXXX");
        assertTrue(out.contains("time.short=HH:mm XXXX"), "expected a warning about time.short:\n" + out);
    }

    @Test
    void minusNeverEqualsGroupingSeparator() throws Exception {
        runScenario("minus-clash-grouping", "-Dlocaleformats.lv-LV.number.grouping=-");
    }

    @Test
    void unknownCurrencyCodeWarnsOnce() throws Exception {
        String out = runScenario("unknown-currency", "-Dlocaleformats.lv-LV.currency.code=EURO");
        int warnings = out.split("currency.code=EURO", -1).length - 1;
        assertEquals(1, warnings, "expected exactly one warning:\n" + out);
    }

    private static String runScenario(String scenario, String... jvmOptions) throws Exception {
        String java = Paths.get(System.getProperty("java.home"), "bin", "java").toString();
        List<String> cmd = new ArrayList<>();
        cmd.add(java);
        cmd.add("-Djava.locale.providers=SPI,CLDR");
        cmd.addAll(Arrays.asList(jvmOptions));
        cmd.add("-cp");
        cmd.add(testClassPath());
        cmd.add(ScenarioMain.class.getName());
        cmd.add(scenario);

        Path outputFile = Files.createTempFile("locale-formats-", ".log");
        Process p = null;
        try {
            p = new ProcessBuilder(cmd)
                    .redirectErrorStream(true)
                    .redirectOutput(outputFile.toFile())
                    .start();
            boolean completed = p.waitFor(60, TimeUnit.SECONDS);
            if (!completed) {
                p.destroyForcibly();
                p.waitFor();
            }

            String output = new String(Files.readAllBytes(outputFile), StandardCharsets.UTF_8);
            System.out.print(output);
            assertTrue(completed, "Scenario " + scenario + " timed out:" + System.lineSeparator() + output);
            assertEquals(0, p.exitValue(), "Scenario " + scenario + " failed:" + System.lineSeparator() + output);
            return output;
        } finally {
            if (p != null && p.isAlive()) {
                p.destroyForcibly();
            }
            Files.deleteIfExists(outputFile);
        }
    }

    /** Surefire exposes the real test classpath; plain IDE runs use java.class.path. */
    private static String testClassPath() {
        String cp = System.getProperty("surefire.test.class.path");
        return (cp == null || cp.isBlank()) ? System.getProperty("java.class.path") : cp;
    }
}
