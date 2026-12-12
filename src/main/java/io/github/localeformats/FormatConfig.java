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
import java.util.IllformedLocaleException;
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
    /** True while load() runs; guarded by the class lock, so only the loading thread sees it. */
    private static boolean loading;
    private static final List<String> SOURCES = Collections.synchronizedList(new ArrayList<>());

    private FormatConfig() {}

    /** Active settings keyed by locale (language + country, no extensions). */
    public static Map<Locale, LocaleSettings> settings() {
        Map<Locale, LocaleSettings> a = active;
        if (a == null) {
            synchronized (FormatConfig.class) {
                if (active == null) {
                    // Anything in load() that asks for a locale service lands back here: answer
                    // "nothing configured" instead of recursing.
                    if (loading) return Collections.emptyMap();
                    loading = true;
                    Map<Locale, LocaleSettings> m;
                    try {
                        m = load();
                    } catch (RuntimeException e) {
                        warn("Could not load configuration, using CLDR formats: " + e);
                        m = new LinkedHashMap<>();
                        SOURCES.clear();   // nothing that load() recorded is active

                    } finally {
                        loading = false;
                    }
                    active = Collections.unmodifiableMap(m);
                }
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
        return settings().get(languageAndCountry(base));
    }

    /** Language + country only. */
    static Locale languageAndCountry(Locale l) {
        return Locale.of(l.getLanguage(), l.getCountry());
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
                // One broken preset must not stop the ones listed after it.
                try (InputStream in = cl.getResourceAsStream(res)) {
                    if (in == null) { warn("Preset listed but missing: " + res); continue; }
                    put(map, read(in, "preset " + name), "preset " + name);
                } catch (IOException | RuntimeException e) {
                    warn("Could not read preset " + name + ": " + e.getMessage());
                }
            }
        } catch (IOException | RuntimeException e) {
            warn("Could not read bundled presets index: " + e.getMessage());
        }
    }

    private static void loadExternalFiles(Map<Locale, LocaleSettings> map) {
        String files = System.getProperty("localeformats.config");
        if (files == null || files.isBlank()) return;
        for (String f : files.split(",")) {
            String name = f.trim();
            if (name.isEmpty()) continue;
            try {
                Path path = Paths.get(name);
                try (InputStream in = Files.newInputStream(path)) {
                    put(map, read(in, path.toString()), "file " + path);
                }
            } catch (IOException | RuntimeException e) {
                warn("Could not read " + name + ": " + e.getMessage());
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
            String origin = "system properties localeformats." + e.getKey() + ".*";
            Locale parsed;
            try {
                parsed = parseLocaleTag(e.getKey());
            } catch (IllegalArgumentException ex) {
                warn("Invalid locale tag in " + origin + " (" + ex.getMessage() + "); ignored");
                continue;
            }
            Locale key = keyFor(parsed, origin);
            if (key == null) continue;
            merge(map, key, LocaleSettings.withoutInvalidValues(e.getValue(), origin));
            SOURCES.add(origin + " -> " + key.toLanguageTag());
        }
    }

    private static void restrictToConfiguredLocales(Map<Locale, LocaleSettings> map) {
        String only = System.getProperty("localeformats.locales");
        if (only == null || only.isBlank()) return;
        List<Locale> keep = new ArrayList<>();
        for (String t : only.split(",")) {
            if (t.isBlank()) continue;
            Locale parsed;
            try {
                parsed = parseLocaleTag(t.trim());
            } catch (IllegalArgumentException ex) {
                warn("Invalid locale tag in localeformats.locales (" + ex.getMessage() + "); ignored");
                continue;
            }
            Locale key = keyFor(parsed, "localeformats.locales");
            if (key != null) keep.add(key);
        }
        map.keySet().retainAll(keep);
        // Keep the diagnostics in step: drop sources of locales that are no longer active.
        synchronized (SOURCES) {
            SOURCES.removeIf(src -> {
                int arrow = src.lastIndexOf(" -> ");
                return arrow >= 0 && !keep.contains(Locale.forLanguageTag(src.substring(arrow + 4)));
            });
        }
    }

    /**
     * Map key (language + country) for a locale, or null with a warning when this library cannot
     * handle it: an empty language would take over Locale.ROOT, and a script or variant would be
     * merged into the plain language-country locale.
     */
    private static Locale keyFor(Locale loc, String origin) {
        Locale base = loc.stripExtensions();
        if (base.getLanguage().isEmpty()) {
            warn("Invalid locale tag in " + origin + " (use a BCP 47 tag such as lv-LV); ignored");
            return null;
        }
        if (!base.getScript().isEmpty() || !base.getVariant().isEmpty() || loc.hasExtensions()) {
            warn("Locale " + base.toLanguageTag() + " in " + origin
                    + " has a script, variant, or extension, which is not supported; ignored");
            return null;
        }
        return languageAndCountry(base);
    }

    static Locale parseLocaleTag(String tag) {
        if (tag == null || !tag.matches("[A-Za-z]{2,8}(?:-[A-Za-z]{2}|-[0-9]{3})?")) {
            throw new IllegalArgumentException("expected a language tag with an optional region");
        }
        try {
            return new Locale.Builder().setLanguageTag(tag).build();
        } catch (IllformedLocaleException e) {
            throw new IllegalArgumentException("malformed BCP 47 tag", e);
        }
    }

    private static void put(Map<Locale, LocaleSettings> map, LocaleSettings s, String origin) {
        Locale key = keyFor(s.locale(), origin);
        if (key == null) return;
        // A later file only overrides the keys it actually sets.
        merge(map, key, LocaleSettings.withoutInvalidValues(s.explicitValues(), origin));
        SOURCES.add(origin + " -> " + key.toLanguageTag());
    }

    private static void merge(Map<Locale, LocaleSettings> map, Locale key, Map<String, String> overrides) {
        LocaleSettings base = map.get(key);
        map.put(key, base == null ? new LocaleSettings(key, overrides) : base.with(overrides));
    }

    static LocaleSettings read(InputStream in, String origin) throws IOException {
        Properties p = new ConfigProperties();
        try (Reader r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            p.load(r);
        }
        if (((ConfigProperties) p).hasDuplicateLocale()) {
            throw new IllegalArgumentException("Duplicate 'locale' key in " + origin);
        }
        return LocaleSettings.fromProperties(p, origin);
    }

    private static final class ConfigProperties extends Properties {
        private boolean duplicateLocale;

        @Override
        public synchronized Object put(Object key, Object value) {
            if ("locale".equals(key) && containsKey(key)) duplicateLocale = true;
            return super.put(key, value);
        }

        boolean hasDuplicateLocale() {
            return duplicateLocale;
        }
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
