package io.github.localeformats;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;

/**
 * Loads locale settings once per JVM, in this order (later wins):
 * <ol>
 *   <li>bundled presets listed in {@code localeformats/presets/index}</li>
 *   <li>files named in {@code -Dlocaleformats.config=/a.properties,/b.properties}</li>
 *   <li>single keys in {@code -Dlocaleformats.<tag>.<key>=value}, e.g. {@code -Dlocaleformats.lv-LV.number.decimal=.}</li>
 * </ol>
 * {@code -Dlocaleformats.locales=lv-LV,de-AT} limits which locales are active.
 * Configuration errors are reported on stderr and never stop the JVM.
 */
public final class FormatConfig {

    private static volatile Map<Locale, LocaleSettings> active;
    private static final List<String> SOURCES = Collections.synchronizedList(new ArrayList<>());

    private FormatConfig() {}

    /** Active settings keyed by locale (language + country, no extensions). */
    public static Map<Locale, LocaleSettings> settings() {
        Map<Locale, LocaleSettings> a = active;
        if (a == null) {
            synchronized (FormatConfig.class) {
                if (active == null) active = Collections.unmodifiableMap(load());
                a = active;
            }
        }
        return a;
    }

    /** Where the settings came from, for diagnostics. */
    public static List<String> sources() {
        settings();
        synchronized (SOURCES) { return new ArrayList<>(SOURCES); }
    }

    /** Settings for a requested locale, or null when this library does not handle it. */
    public static LocaleSettings find(Locale requested) {
        if (requested == null) return null;
        Locale base = requested.stripExtensions();
        if (!base.getVariant().isEmpty() || !base.getScript().isEmpty()) return null;
        return settings().get(new Locale(base.getLanguage(), base.getCountry()));
    }

    static Map<Locale, LocaleSettings> load() {
        Map<Locale, LocaleSettings> map = new LinkedHashMap<>();
        loadBundledPresets(map);
        loadExternalFiles(map);
        applySystemPropertyOverrides(map);
        restrictToConfiguredLocales(map);
        return map;
    }

    private static void loadBundledPresets(Map<Locale, LocaleSettings> map) {
        ClassLoader cl = FormatConfig.class.getClassLoader();
        try (InputStream idx = cl.getResourceAsStream("localeformats/presets/index")) {
            if (idx == null) return;
            String text = new String(idx.readAllBytes(), StandardCharsets.UTF_8);
            for (String line : text.split("\\R")) {
                String name = line.trim();
                if (name.isEmpty() || name.startsWith("#")) continue;
                String res = "localeformats/presets/" + name;
                try (InputStream in = cl.getResourceAsStream(res)) {
                    if (in == null) { warn("Preset listed but missing: " + res); continue; }
                    put(map, read(in, "preset " + name), "preset " + name);
                }
            }
        } catch (IOException | RuntimeException e) {
            warn("Could not read bundled presets: " + e.getMessage());
        }
    }

    private static void loadExternalFiles(Map<Locale, LocaleSettings> map) {
        String files = System.getProperty("localeformats.config");
        if (files == null || files.isBlank()) return;
        for (String f : files.split(",")) {
            Path path = Paths.get(f.trim());
            try (InputStream in = Files.newInputStream(path)) {
                put(map, read(in, path.toString()), "file " + path);
            } catch (IOException | RuntimeException e) {
                warn("Could not read " + path + ": " + e.getMessage());
            }
        }
    }

    private static void applySystemPropertyOverrides(Map<Locale, LocaleSettings> map) {
        Map<String, Map<String, String>> byTag = new TreeMap<>();
        for (String name : System.getProperties().stringPropertyNames()) {
            if (!name.startsWith("localeformats.")) continue;
            String rest = name.substring("localeformats.".length());
            int dot = rest.indexOf('.');
            if (dot <= 0) continue;                         // localeformats.config, localeformats.locales
            String tag = rest.substring(0, dot), key = rest.substring(dot + 1);
            if (!LocaleSettings.DEFAULTS.containsKey(key)) continue;
            byTag.computeIfAbsent(tag, t -> new TreeMap<>()).put(key, System.getProperty(name));
        }
        for (Map.Entry<String, Map<String, String>> e : byTag.entrySet()) {
            Locale loc = Locale.forLanguageTag(e.getKey());
            Locale key = new Locale(loc.getLanguage(), loc.getCountry());
            LocaleSettings base = map.get(key);
            map.put(key, base != null ? base.with(e.getValue()) : new LocaleSettings(key, e.getValue()));
            SOURCES.add("system properties localeformats." + e.getKey() + ".*");
        }
    }

    private static void restrictToConfiguredLocales(Map<Locale, LocaleSettings> map) {
        String only = System.getProperty("localeformats.locales");
        if (only == null || only.isBlank()) return;
        List<Locale> keep = new ArrayList<>();
        for (String t : only.split(",")) {
            Locale l = Locale.forLanguageTag(t.trim());
            keep.add(new Locale(l.getLanguage(), l.getCountry()));
        }
        map.keySet().retainAll(keep);
    }

    private static void put(Map<Locale, LocaleSettings> map, LocaleSettings s, String origin) {
        Locale key = new Locale(s.locale().getLanguage(), s.locale().getCountry());
        LocaleSettings base = map.get(key);
        // A later file only overrides the keys it actually sets.
        Map<String, String> overrides = s.explicitValues();
        map.put(key, base == null ? new LocaleSettings(key, overrides) : base.with(overrides));
        SOURCES.add(origin + " -> " + key.toLanguageTag());
    }

    private static LocaleSettings read(InputStream in, String origin) throws IOException {
        Properties p = new Properties();
        try (Reader r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            p.load(r);
        }
        return LocaleSettings.fromProperties(p, origin);
    }

    static void warn(String msg) {
        System.err.println("[locale-formats] " + msg);
    }

    /** For tests only: forget the loaded configuration. */
    static synchronized void resetForTests() {
        active = null;
        SOURCES.clear();
    }
}
