# locale-formats: a plain-language guide

This guide is for people who look after servers or business applications but are not
programmers. It explains what locale-formats does, how to install it, and how to change the
date and number formats it uses. The README has the technical details.

---

## What it does, in one minute

Many business programs are written in **Java**, for example web applications, reporting tools and
BI servers. Java decides on its own how to show dates and numbers in each language. It does
**not** follow the regional settings you chose in Windows, and on Linux it has no way to.

So after a program moves to a new server, or to Linux, dates and numbers can suddenly look
different. For Latvian:

| What you see | You expect | Java shows by itself | With locale-formats |
|---|---|---|---|
| Short date | `31.12.2026` | `31.12.26` | `31.12.2026` |
| Medium date | `31.12.2026` | `2026. gada 31. dec.` | `31.12.2026` |
| Decimal mark | your company's choice | always `,` | your choice: `,` or `.` |

**locale-formats** is one small file you add to the server. It tells Java which date and number
formats to use. The program itself is not changed, and nobody has to edit its code.

---

## Do I need it?

You probably do if any of these is true:

- Dates in reports or screens changed after a server move or a Java upgrade.
- Two servers running the same program show dates differently.
- A year shows as two digits (`26`) where you need four (`2026`).
- Users type `31.12.2026` and the program reads it wrongly or rejects it.
- You need a decimal **dot** instead of a comma, or the other way round.

---

## What you need before you start

- **Access to the server** where the program runs, with permission to change its start-up
  settings and restart it.
- **Java 21 or newer** on that server. Older Java versions (8, 11, 17) are not supported. If you are not sure, ask
  the program's supplier.
- **About 15 minutes**, plus a moment when the program can be restarted.

---

## Step 1: Get the file

You need one file from the project's **Releases** page on GitHub:
<https://github.com/rieksts/locale-formats/releases>

On that page the file name **includes the version**, for example `locale-formats-0.1.3.jar`.
Next to it is a small file `locale-formats-0.1.3.jar.sha256`, which lets you check that the
download is complete and unchanged. The rest of this guide uses the fixed name
`locale-formats.jar`, so after downloading you give the file that name (see Step 2 for why).

The commands below download version 0.1.3, check it and set up the fixed name in one go. For a
newer version, change only the first line.

**Linux:**

```bash
V=0.1.3
sudo mkdir -p /opt/locale-formats && cd /opt/locale-formats
sudo curl -fLO https://github.com/rieksts/locale-formats/releases/download/v$V/locale-formats-$V.jar
sudo curl -fLO https://github.com/rieksts/locale-formats/releases/download/v$V/locale-formats-$V.jar.sha256
sha256sum -c locale-formats-$V.jar.sha256
sudo chmod 644 locale-formats-$V.jar
sudo ln -sfn locale-formats-$V.jar locale-formats.jar
```

`sha256sum -c` must print `locale-formats-0.1.3.jar: OK`. If it prints `FAILED`, delete the file
and download it again. The last line creates `locale-formats.jar` as a *link* (a shortcut) that
points to the versioned file.

**Windows (PowerShell, run as administrator):**

```powershell
$V = "0.1.3"
New-Item -ItemType Directory -Force C:\locale-formats | Out-Null
Set-Location C:\locale-formats
$base = "https://github.com/rieksts/locale-formats/releases/download/v$V"
Invoke-WebRequest "$base/locale-formats-$V.jar" -OutFile "locale-formats-$V.jar" -UseBasicParsing
Invoke-WebRequest "$base/locale-formats-$V.jar.sha256" -OutFile "locale-formats-$V.jar.sha256" -UseBasicParsing
$expected = (-split (Get-Content "locale-formats-$V.jar.sha256" -Raw))[0]
$actual = (Get-FileHash "locale-formats-$V.jar" -Algorithm SHA256).Hash
if ($actual -eq $expected) { "OK" } else { "MISMATCH: do not use this file" }
Copy-Item "locale-formats-$V.jar" C:\locale-formats\locale-formats.jar -Force
```

The check must print `OK`. On Windows no link is needed: the last line simply copies the file to
`C:\locale-formats\locale-formats.jar`. Keep the versioned file too; you need it to go back to
this version later.

**Servers without internet access:** download both files on your own PC from the Releases page,
then copy them to the server. For Linux, for example:

```bash
scp locale-formats-0.1.3.jar locale-formats-0.1.3.jar.sha256 you@your-server:/tmp/
```

Then, on the server, move them into the folder and run the remaining commands from above:

```bash
V=0.1.3
sudo mkdir -p /opt/locale-formats
sudo mv /tmp/locale-formats-$V.jar /tmp/locale-formats-$V.jar.sha256 /opt/locale-formats/
cd /opt/locale-formats
sha256sum -c locale-formats-$V.jar.sha256
sudo chmod 644 locale-formats-$V.jar
sudo ln -sfn locale-formats-$V.jar locale-formats.jar
```

For a Windows server, copy the two files to `C:\locale-formats` (for example through a shared
folder or Remote Desktop) and run the Windows commands from `$expected = ...` onwards.

If the Releases page is empty, ask a developer to build the file (see "Build it yourself" at the
end of this guide).

## Step 2: Put it in a fixed place

The file must be in a folder that won't be cleaned up or moved, under a name that does not
change. After Step 1 it is here:

- Windows: `C:\locale-formats\locale-formats.jar`
- Linux: `/opt/locale-formats/locale-formats.jar` (a link to `locale-formats-0.1.3.jar`)

**Why the fixed name matters:** the start-up settings in Step 3 (`setenv.sh` or `setenv.bat`,
or the Tomcat settings program) contain this path. Because the name never changes, you never
have to edit those settings again when you upgrade. You only replace the file, or on Linux
point the link to the new file (see "Upgrading to a new version").

> **Important:** do not put it into the program's own folders, such as `lib` or `WEB-INF\lib`.
> Java will not pick it up there.

## Step 3: Tell Java to use it

Java needs two pieces of information when the program starts:

1. **Where the file is.** This is called the *classpath*.
2. **That it should use it.** This is the setting `-Djava.locale.providers=SPI,CLDR`.

Where you enter these depends on how the program is started. The most common case is
**Apache Tomcat**, a server that runs many web applications.

### Tomcat installed as a Windows service

1. Open the Tomcat settings program. It is in Tomcat's `bin` folder and is called
   `tomcat9w.exe`, `tomcat10w.exe` or similar, depending on the version.
2. Go to the **Java** tab.
3. In the **Java Classpath** box, go to the very end of the existing text and add:
   ```
   ;C:\locale-formats\locale-formats.jar
   ```
   (The semicolon at the start separates it from what is already there.)
4. In the **Java Options** box, add this as a new line at the end:
   ```
   -Djava.locale.providers=SPI,CLDR
   ```
5. Click **OK**, then restart the Tomcat service (Windows **Services** → Tomcat → **Restart**).

### Tomcat on Linux

1. Open, or create, the file `bin/setenv.sh` in the Tomcat folder.
2. Add these two lines:
   ```bash
   CLASSPATH="$CLASSPATH:/opt/locale-formats/locale-formats.jar"
   CATALINA_OPTS="$CATALINA_OPTS -Djava.locale.providers=SPI,CLDR"
   ```
3. Restart Tomcat.

### Any other program

Give the program's supplier or your developer this text. They will know where it goes:

> Please add `locale-formats.jar` to the JVM classpath (not to the application's own library
> folder) and add the JVM option `-Djava.locale.providers=SPI,CLDR`.

> **Note for programs started with `java -jar ...`** (for example Spring Boot applications):
> with this start method Java ignores the usual classpath setting. Ask a developer to check
> how to add the file for that program.

## Step 4: Check that it works

Run the built-in check on the server. It prints the settings locale-formats found and how Java
now shows dates and numbers.

**Linux:**

```bash
java -Djava.locale.providers=SPI,CLDR -jar /opt/locale-formats/locale-formats.jar lv-LV
```

**Windows (PowerShell):**

```powershell
java "-Djava.locale.providers=SPI,CLDR" -jar C:\locale-formats\locale-formats.jar lv-LV
```

(In PowerShell the `-D...` part must be in quotes, otherwise PowerShell splits it at the comma.)

If you get `java: command not found` (Linux) or `'java' is not recognized` (Windows), type the
full path to the Java the program uses instead of `java`, for example
`/usr/lib/jvm/java-21-openjdk/bin/java` or `& "C:\Program Files\Java\jdk-21\bin\java.exe"` in
PowerShell. For Tomcat on Windows, the **Java** tab of the settings program shows which Java that
is. If you get `Unable to access jarfile`, see "If something doesn't work" below.

Under `Sources:` you should see:

```
  preset lv-LV.properties -> lv-LV
```

This means the built-in Latvian formats were found. If you use your own settings file (see
"Changing the formats"), it is listed here too.

At the end of the output you should see lines like these:

```
  -- formatted by this JVM --
  short date        31.12.2026
  medium date       31.12.2026
  long date         2026. gada 31. decembris
  short date+time   31.12.2026 14:30
  number            -1␣234␣567,89
  currency          1␣234,50␣€
```

The `␣` sign marks a non-breaking space: a space that never breaks across lines. The check
prints it as `␣` so you can see it. In the program it looks like a normal space.

Near the top, lines such as `default locale (FORMAT)  = en-US` are fine. They show the
server's own default language, and do not need to be `lv-LV`: the check above asks for `lv-LV`
directly, and so do programs that show Latvian to their users.

If you see this line, the `-Djava.locale.providers=SPI,CLDR` part is missing:

```
WARNING: start Java with -Djava.locale.providers=SPI,CLDR or these settings are ignored.
```

Finally, open the program itself and look at a screen or report that shows dates.

---

## Upgrading to a new version

Java reads `locale-formats.jar` only when it starts, so an upgrade always ends with a restart.

**Linux:**

1. Download and check the new version, exactly as in Step 1, with the new version number in the
   first line (for example `V=0.1.4`). The last command, `ln -sfn`, points `locale-formats.jar`
   to the new file. The old file stays in the folder.
2. Check where the link points:
   ```bash
   ls -l /opt/locale-formats
   ```
   You should see `locale-formats.jar -> locale-formats-0.1.4.jar`.
3. Restart Tomcat.
4. Run the check from Step 4.

**Windows:**

1. Download and check the new version with the commands from Step 1, but **without the last
   line** (`Copy-Item ...`).
2. Stop the Tomcat service. Windows does not allow replacing the file while Tomcat uses it.
3. Run the `Copy-Item` line from Step 1.
4. Start the Tomcat service, and run the check from Step 4.

**Going back to the old version (rollback):** point the link back to the old file, then restart
Tomcat. On Linux:

```bash
cd /opt/locale-formats
sudo ln -sfn locale-formats-0.1.2.jar locale-formats.jar
```

On Windows, stop Tomcat, then copy the old file over the fixed name and start Tomcat again:

```powershell
Copy-Item C:\locale-formats\locale-formats-0.1.2.jar C:\locale-formats\locale-formats.jar -Force
```

Because the settings in Step 3 always use the fixed name, they never change during an upgrade or
a rollback.

---

## Changing the formats

locale-formats already includes the usual Latvian formats. If you want something different, for
example ISO dates (`2026-12-31`) or a decimal dot, you write a short **settings file**.

### 1. Create the settings file

Create a plain text file, for example `C:\locale-formats\company.properties`. Use Notepad or any
plain-text editor, not Word. Save it with **UTF-8** encoding, which Notepad uses by default.

Example: ISO dates and a decimal dot for Latvia.

```properties
# Lines starting with # are comments.
locale=lv-LV
date.short=yyyy-MM-dd
number.decimal=.
number.grouping=space
```

You only need to write the lines you want to **change**. Everything else stays as it was.

### 2. Tell Java where the file is

Add one more setting, in the same place as in Step 3:

```
-Dlocaleformats.config=C:\locale-formats\company.properties
```

On Linux, add it to `setenv.sh`:

```bash
CATALINA_OPTS="$CATALINA_OPTS -Dlocaleformats.config=/opt/locale-formats/company.properties"
```

Restart the program, and run the check from Step 4 again.

### What you can write in the file

| Line | What it changes | Example |
|---|---|---|
| `locale=` | Which language and country this file is for. **Always required.** | `lv-LV` |
| `date.short=` | The short date, used most often | `dd.MM.yyyy` |
| `date.medium=` | The medium date | `dd.MM.yyyy` |
| `date.long=` | The long date | `d. MMMM yyyy` |
| `time.short=` | Time without seconds | `HH:mm` |
| `time.medium=` | Time with seconds | `HH:mm:ss` |
| `datetime.separator=` | What goes between date and time | a space (the default) or `T` |
| `number.decimal=` | Decimal mark | `,` or `.` |
| `number.grouping=` | What separates thousands | see below |
| `number.minus=` | Minus sign | `-` |
| `currency.code=` | Currency | `EUR` |
| `currency.symbol=` | Currency symbol | `€` |

### How to write a date or time

Letters stand for parts of the date. Everything else (dots, dashes, slashes, spaces) is printed as
it is.

| Write | Means | Example for 31 December 2026, 14:30:05 |
|---|---|---|
| `dd` | day, two digits | `31` |
| `d` | day, without a leading zero | `31` (and `5` for the 5th) |
| `MM` | month, two digits | `12` |
| `MMMM` | month name | `decembris` |
| `yyyy` | year, four digits | `2026` |
| `yy` | year, two digits | `26` |
| `HH` | hour, 00–23 | `14` |
| `mm` | minutes (lower case) | `30` |
| `ss` | seconds | `05` |
| `EEEE` | weekday name | `ceturtdiena` |

> Watch the case: **`MM` is month, `mm` is minutes.**
> To print a word, put it in single quotes: `yyyy. 'gada' d. MMMM` → `2026. gada 31. decembris`.

Common date formats:

| You want | Write |
|---|---|
| `31.12.2026` | `dd.MM.yyyy` |
| `2026-12-31` | `yyyy-MM-dd` |
| `31/12/2026` | `dd/MM/yyyy` |
| `12/31/2026` | `MM/dd/yyyy` |

### Thousands separator

| Write | Result for one million |
|---|---|
| `nbsp` (default) | `1 000 000` (the space never breaks across lines) |
| `space` | `1 000 000` |
| `dot` | `1.000.000` |
| `comma` | `1,000,000` |
| `apostrophe` | `1'000'000` |
| `none` | `1000000` |

If the thousands separator is set to the same character as the decimal mark, locale-formats uses
a space instead. This stops numbers from becoming unreadable.

### Changing just one thing without a file

You can also change a single setting directly, in the same place as in Step 3. For example, a
decimal dot for Latvia:

```
-Dlocaleformats.lv-LV.number.decimal=.
```

The pattern is `-Dlocaleformats.` + language-country + `.` + setting name + `=` + value.

---

## If something doesn't work

| What you see | Likely cause | What to do |
|---|---|---|
| Nothing changed | The program was not restarted | Restart it completely |
| Nothing changed, and the check shows a `WARNING` | `-Djava.locale.providers=SPI,CLDR` is missing | Add it (Step 3) |
| Nothing changed, and the check output looks right | The file is in the wrong folder, or the program uses newer Java date functions (see "What it does not change") | Check Step 2. Otherwise ask the supplier |
| One setting is ignored | A typing mistake in the settings file | Look at the program's log for lines starting with `[locale-formats]`. They say what was wrong |
| `Could not read ...` in the log | The settings file path is wrong | Check the path in `-Dlocaleformats.config=` |
| `Invalid locale tag ...` in the log | Language and country were written wrongly | Use a dash and the right case: `lv-LV`, not `lv_LV` or `LV-lv` |
| `Invalid pattern ...` in the log | The date format contains a letter Java doesn't know | Check the letters against the date table above. Put words in single quotes |
| `Error: Unable to access jarfile ...` when running the check | Java cannot find or open the file at that path | See below |

**"Unable to access jarfile".** Java looked for the file at the path you typed and could not
open it. Check these, in order:

- **Wrong name.** The downloaded file is called `locale-formats-0.1.3.jar`, not
  `locale-formats.jar`. Create the fixed name as in Step 1 (the `ln -sfn` line on Linux, the
  `Copy-Item` line on Windows).
- **Missing file.** Look at what is really in the folder: `ls -l /opt/locale-formats` on Linux,
  `Get-ChildItem C:\locale-formats` on Windows. On Linux, a link to a file that is not there is
  shown in `ls -l` but still gives this error; run the Step 1 commands again.
- **Permissions (Linux).** The user that runs Java (for Tomcat often `tomcat`) must be able to
  open the folder and read the file. `ls -l` should show `-rw-r--r--` for the file. Fix it with:
  ```bash
  sudo chmod 755 /opt/locale-formats
  sudo chmod 644 /opt/locale-formats/locale-formats-*.jar
  ```
- **Linux path on Windows, or the other way round.** `/opt/locale-formats/...` works only on
  Linux, `C:\locale-formats\...` only on Windows.

Tomcat itself does not show this error: if the path in Step 3 is wrong, Java quietly ignores it
and the formats simply don't change. That is why it is worth running the check with exactly the
path you put into Step 3.

**Where is the log?** For Tomcat on Windows, look in Tomcat's `logs` folder for a file named like
`tomcat10-stderr.2026-12-12.log`. For Tomcat on Linux, look at `logs/catalina.out`. For other
programs, ask the supplier where "standard error" output goes.

A mistake in the settings never stops the program. locale-formats writes a warning to the log
and keeps using the previous or default value.

---

## What it does not change

- **Programs that use Java's newer date functions** (called `java.time`). Java does not yet let
  locale-formats change those. Most server programs and reports use the older functions, which
  *are* covered. If dates still look wrong in one particular program, this may be the reason.
- **Programs not written in Java.**
- **Dates formatted in the web browser** by the page itself.
- **Month and weekday names.** These still come from Java's own data.

---

## Words used in this guide

| Word | Meaning |
|---|---|
| **Java** | The platform many business programs run on |
| **JAR file** | A file containing a Java program or add-on, here `locale-formats.jar` |
| **JVM** | The running Java program on the server. Settings like `-D...` are given to it at start-up |
| **Classpath** | The list of places where Java looks for JAR files |
| **Locale** | A language and country pair, such as `lv-LV` (Latvian, Latvia) or `de-AT` (German, Austria) |
| **Tomcat** | A widely used server for Java web applications |

---

## Build it yourself (for developers)

```bash
git clone https://github.com/rieksts/locale-formats.git
cd locale-formats
./mvnw verify          # Windows: mvnw.cmd verify
```

The file is created at `target/locale-formats.jar`. Only Java 21 or newer is needed; Maven is
downloaded automatically.
