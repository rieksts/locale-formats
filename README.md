# locale-formats

**Custom locale formats for the JVM: Windows-style regional settings for Java on Linux, Windows and macOS.** Define date patterns and
number separators per locale in a properties file, and every Java application in the JVM uses them: Tomcat apps,
BI servers, reports, batch jobs. No code changes in the application.

> **Not a developer?** Read the [plain-language guide](docs/GUIDE.md): what it does, how to
> install it step by step, and how to change the formats.

## The problem

On Windows and macOS, Java can read the OS regional settings (custom date format, decimal
separator) when started with the `HOST` locale provider. On Linux it can't: Java ignores the OS
locale settings and uses its built-in CLDR data. After moving an
application from Windows to Linux, formats silently change. For Latvian:

| Value | Windows (custom Region settings) | Linux, plain Java 21 | Linux + locale-formats |
|---|---|---|---|
| Short date | `31.12.2026` | `31.12.26` | `31.12.2026` |
| Medium date | `31.12.2026` | `2026. gada 31. dec.` | `31.12.2026` |
| Decimal separator | your choice | fixed by CLDR | your choice (`,` or `.`) |

The old workaround, `-Djava.locale.providers=COMPAT`, is worse: on Java 21 it formats the Latvian
short date as `26.12.31`, parses `31.12.2026` into the wrong year, and was removed in Java 23.

## How it works

Java's standard Locale Service Provider Interface (`java.text.spi.DateFormatProvider`,
`DecimalFormatSymbolsProvider`) lets a JAR on the classpath supply formats for a locale. With
`-Djava.locale.providers=SPI,CLDR`, Java asks this JAR first and falls back to CLDR for every
locale it doesn't configure. Month and day names still come from CLDR.

## Install from a release

Each [GitHub Release](https://github.com/rieksts/locale-formats/releases) has
`locale-formats-<version>.jar` and its `.sha256` checksum. Download both, verify, and link the
versioned file to the stable name `locale-formats.jar` that the Tomcat settings below use:

```bash
V=0.1.3
sudo mkdir -p /opt/locale-formats && cd /opt/locale-formats
sudo curl -fLO https://github.com/rieksts/locale-formats/releases/download/v$V/locale-formats-$V.jar
sudo curl -fLO https://github.com/rieksts/locale-formats/releases/download/v$V/locale-formats-$V.jar.sha256
sha256sum -c locale-formats-$V.jar.sha256
sudo chmod 644 locale-formats-$V.jar
sudo ln -sfn locale-formats-$V.jar locale-formats.jar
```

Windows (PowerShell), offline servers, upgrade and rollback: see the [guide](docs/GUIDE.md).

## Quick start (build from source)

```bash
mvn verify            # builds target/locale-formats.jar and runs the tests (JDK 21+, Maven 3.6+)

java -Djava.locale.providers=SPI,CLDR -cp target/locale-formats.jar:your-app.jar com.example.App
```

Check what the JVM will do:

```bash
java -Djava.locale.providers=SPI,CLDR -jar target/locale-formats.jar lv-LV
```

The diagnostics include the FORMAT and DISPLAY default locales, effective timezone, and JVM
classpath.

### Tomcat

The JAR must be on the JVM classpath (not `$CATALINA_HOME/lib`, not `WEB-INF/lib`).
In `bin/setenv.sh`:

```bash
CLASSPATH="$CLASSPATH:/opt/locale-formats/locale-formats.jar"
CATALINA_OPTS="$CATALINA_OPTS -Djava.locale.providers=SPI,CLDR"
CATALINA_OPTS="$CATALINA_OPTS -Dlocaleformats.config=/etc/locale-formats/company.properties"   # optional
```

### Windows

The same JAR works on Windows. It's useful there too:

- **Same formats everywhere.** Formats come from your properties file instead of each machine's
  Region settings, so Windows and Linux servers show identical dates and numbers.
- **Services under system accounts.** Tomcat installed as a Windows service usually runs as
  Local System, which has its own regional settings, not those of the admin who configured the
  Region dialog. With this JAR the service account's settings no longer matter.
- **No dependency on `HOST`.** Java uses Windows Region settings only when started with
  `-Djava.locale.providers=HOST,...`; that is not the default.

**Tomcat as a Windows service:** open `tomcat10w.exe` → **Java** tab.

- Append to *Java Classpath* (`;` is the separator on Windows):
  `;C:\locale-formats\locale-formats.jar`
- Add to *Java Options*, one per line:
  ```
  -Djava.locale.providers=SPI,CLDR
  -Dlocaleformats.config=C:\locale-formats\company.properties
  ```

**Tomcat started from scripts:** in `bin\setenv.bat`:

```bat
set "CLASSPATH=%CLASSPATH%;C:\locale-formats\locale-formats.jar"
set "CATALINA_OPTS=%CATALINA_OPTS% -Djava.locale.providers=SPI,CLDR"
set "CATALINA_OPTS=%CATALINA_OPTS% -Dlocaleformats.config=C:\locale-formats\company.properties"
```

**Check it:**

```bat
java -Djava.locale.providers=SPI,CLDR -jar C:\locale-formats\locale-formats.jar lv-LV
```

**Build on Windows:** `mvn verify` in Command Prompt, PowerShell or Git Bash.

### macOS

The JAR works the same on macOS. Java there can read System Settings only with
`-Djava.locale.providers=HOST,...`, so the reasons to use it match Windows: identical formats on
every machine, and services (launchd) that don't depend on a logged-in user's settings.

**Tomcat from Homebrew** (`brew install tomcat`): put the same lines as on Linux in
`$(brew --prefix tomcat)/libexec/bin/setenv.sh`:

```bash
CLASSPATH="$CLASSPATH:/usr/local/locale-formats/locale-formats.jar"
CATALINA_OPTS="$CATALINA_OPTS -Djava.locale.providers=SPI,CLDR"
CATALINA_OPTS="$CATALINA_OPTS -Dlocaleformats.config=/usr/local/locale-formats/company.properties"
```

**Any Java app:** `java -Djava.locale.providers=SPI,CLDR -cp locale-formats.jar:your-app.jar com.example.App`
(`:` separates classpath entries on macOS and Linux, `;` on Windows).

**Check it:**

```bash
java -Djava.locale.providers=SPI,CLDR -jar locale-formats.jar lv-LV
```

**Build on macOS:** `mvn verify` (`brew install maven` if needed).

## Configuration

Settings load in this order; later sources override single keys of earlier ones:

1. Bundled presets (`src/main/resources/localeformats/presets/`), currently `lv-LV`
2. Files in `-Dlocaleformats.config=/path/a.properties,/path/b.properties`
3. Single keys: `-Dlocaleformats.<tag>.<key>=value`, e.g. `-Dlocaleformats.lv-LV.number.decimal=.`

`-Dlocaleformats.locales=lv-LV,et-EE` limits which locales are active. Errors are logged to stderr
with the prefix `[locale-formats]` and never stop the JVM.

### Keys

| Key | Default | Example |
|---|---|---|
| `locale` | (required in files) | `lv-LV` |
| `date.short` / `date.medium` / `date.long` / `date.full` | ISO-style | `dd.MM.yyyy` |
| `time.short` / `time.medium` / `time.long` / `time.full` | `HH:mm` ... | `HH:mm:ss` |
| `datetime.separator` | one space | `T`, `, ` (printed as literal text; a value already quoted as SimpleDateFormat literal text, such as `'T'`, is used as given; in a file an empty value means one space, in a `-D` property no separator) |
| `number.decimal` | `.` | `,` |
| `number.grouping` | `nbsp` | `space`, `narrow-nbsp`, `dot`, `comma`, `apostrophe`, `none`, or any character |
| `number.minus` | `-` | |
| `currency.code` / `currency.symbol` | the country's currency | `EUR` / `€` |

Patterns use [SimpleDateFormat](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/text/SimpleDateFormat.html) syntax.
If grouping equals the decimal separator, grouping falls back to a non-breaking space; a minus
sign equal to either separator falls back to `-` (or `−` if `-` is a separator). With
`number.grouping=none`, number formats for that locale keep CLDR's patterns for that locale
(currency sign placement, percent, compact forms) with grouping turned off. An invalid date or
time pattern, or an unknown `currency.code`, is ignored with one warning at startup, and the
earlier or default value is used. Locale tags are parsed strictly as BCP 47 and must be a language
with an optional region (`lv-LV`); malformed tags, scripts, variants, and extensions are ignored
with a warning. A file with a duplicate `locale` key is rejected, and unexpected property keys
warn and are ignored. Decimal and minus separators must be one non-whitespace BMP character;
grouping may also be one whitespace BMP character or a documented name such as `nbsp` or `space`.
Control characters and supplementary Unicode characters are not supported as numeric separators.

### Example: decimal dot and ISO dates for Latvia

```properties
# /etc/locale-formats/company.properties
locale=lv-LV
date.short=yyyy-MM-dd
number.decimal=.
number.grouping=space
```

## Limits

- Covers `java.text` (`DateFormat`, `NumberFormat`, `DecimalFormatSymbols`, `SimpleDateFormat`
  without a pattern). Most server apps and JSP code use these.
- Does **not** cover `java.time.format.DateTimeFormatter.ofLocalizedDate(...)`: Java 21 has no SPI
  for java.time patterns. (JDK 28 early-access docs list a `DateTimeFormatterPatternProvider`;
  support can be added when it ships.)
- Native processes and browser JavaScript don't use Java's locale data.

## GitHub workflows

| Workflow | Runs when | What it does |
|---|---|---|
| `build` (`ci.yml`) | Every push and pull request | `mvn verify` on Linux, Windows and macOS with Java 21 and 25 |
| `release` (`release.yml`) | A tag `v*` is pushed | Builds the JAR and publishes a GitHub Release with the JAR and its SHA-256 checksum |
| `codeql` (`codeql.yml`) | Pushes and PRs to `main`, and weekly | Security scan; findings appear under the Security tab |
| Dependabot (`dependabot.yml`) | Weekly | Opens pull requests for updated GitHub Actions, Maven plugins and JUnit |

To publish a release:

```bash
git tag -a vX.Y.Z -m "locale-formats X.Y.Z"
git push origin vX.Y.Z
```

## Contributing presets

Add `xx-YY.properties` to `src/main/resources/localeformats/presets/`, list it in `index`, add a
scenario to `ScenarioMain` and a test method to `LocaleFormatsTest`, and describe the source of
the formats (national standard, Windows default). Run `mvn verify` before opening a pull request.

## Project status

Latest release: 0.1.3. Development version: 0.1.4-SNAPSHOT. Maven build, requires Java 21 or
newer. Tests pass on Java 25 on Windows; CI covers Java 21 and 25 on Linux, Windows and macOS.

Tip: run `mvn wrapper:wrapper` once and commit the generated `mvnw` files, so contributors can
build with `./mvnw verify` without installing Maven.

## License

[MIT](LICENSE)
