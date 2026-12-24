# Toolchain + stock APK inventory — 24 Dec 2026

Groundwork for building Zee Morphe Patches from Gradle source. Zahid
approved compile/test of workspace source 24 Dec 23:31 PKT.

## Template inspected

`~/workspace/brave-1.102.72-patches/template/` (untouched Morphe template):

- `settings.gradle.kts`: `rootProject.name`, pluginManagement
  (gradlePluginPortal + google), plugin `software.morphe.patches` **2.3.1**,
  `SettingsExtension` with `extensions/proguard-rules.pro`.
- `patches/build.gradle.kts`: AnimalSniffer plugin, `patches { about {} }`,
  gson compileOnly + patchListGeneratorClasspath, gummy-bears API-26
  signature, tasks `generatePatchesList` (mainClass
  `util.PatchListGeneratorKt`), `desugarPatchesClasses` (D8, minApi 26),
  `extractPatchesClasses`, `checkAndroidApi` (wired into `check`,
  `buildAndroid`, `publish` → `generatePatchesList`).
- `extensions/extension/build.gradle.kts`:
  `extension { name = "extensions/extension.mpe" }`,
  `android { namespace = "app.template.extension" }`, plus
  `src/main/AndroidManifest.xml` (`<manifest/>`) and Java source.
- `gradle/libs.versions.toml`: morphe-patcher **2.9.0** in template
  (pinned to **2.9.1** here), smali `a68ae1212f`, gson 2.15.0,
  animalsniffer 2.0.1, gummy-bears 0.16.0.
- Wrapper: Gradle **9.9.4** (`gradle-9.9.4-bin.zip`, sha256 in
  `gradle-wrapper.properties`), `gradle.properties` (parallel, caching,
  version 1.0.0), root `build.gradle.kts` (comment only).
- `.github/workflows/release.yml`: checkout@v7, setup-java@v6 temurin 21,
  setup-node, semantic-release; fallback verify step runs
  `./gradlew :patches:buildAndroid clean --no-daemon`. Bundle output:
  `patches/build/libs/patches-*.mpp`. (Our draft CI is build-only; see
  `.github/workflows/build.yml`.)

Skeleton `kotlin-project-skeleton/` had only settings + patches/build
(Zee about block, group `app.zee`) + README; those values were kept.

## Files created here

`settings.gradle.kts`, `patches/build.gradle.kts` (template + Zee about,
group `app.zee`, version 1.0.0), `gradle/libs.versions.toml`
(patcher 2.9.1), `gradlew`/`gradlew.bat`/`gradle/wrapper/*` (copied from
template), `extensions/proguard-rules.pro` (template),
`extensions/beeper/build.gradle.kts` (`extensions/gmscore.mpe`,
namespace `app.template.extension`),
`extensions/vivaldi/build.gradle.kts` (`extensions/extension.mpe`,
namespace `zee.vivaldi`), `.github/workflows/build.yml`, `README.md`,
this file. `patches/src` was not touched by this groundwork.

## Local toolchain

All under `~/workspace/brave-1.102.72-patches/toolchain/` (nothing on PATH;
`java` is not installed system-wide):

- JDK: `jdk-21.0.13.1+2` — Temurin OpenJDK 21.0.13.1+2 LTS (verified
  `java -version`).
- Gradle: `gradle-9.9.4/bin/gradle` (verified `--version`: Gradle 9.9.4,
  Kotlin 2.4.21, Launcher JVM 21.0.13.1) + `gradle-9.9.4-bin.zip`.
- Android SDK: `android-sdk/` with build-tools 35.0.0 (aapt/aapt2/d8/
  apksigner), cmdline-tools, platform-tools, emulator — **no
  `platforms/` directory**, so AGP extension builds may need a platform
  install (`platforms;android-35` or whatever the plugin requests).
- `morphe-patcher-2.9.1.jar`, `patcher-api.jar`,
  `morphe-desktop-2.8.0-all.jar`, `truststore.jks`, kotlinc 2.3/2.4.

## Build attempt — exact result (FAILED in sandbox, network policy)

Environment: `JAVA_HOME=toolchain/jdk-21.0.13.1+2`,
`ANDROID_HOME=toolchain/android-sdk`, `GRADLE_USER_HOME=/tmp/zee-gradle-home`.

1. `./gradlew tasks --no-daemon`:
   ```
   Fetching distribution.
   Downloading https://services.gradle.org/distributions/gradle-9.9.4-bin.zip
   Attempt 1/1 failed. Reason: Unsupported or unrecognized SSL message
   javax.net.ssl.SSLException: Unsupported or unrecognized SSL message
   ```
   EXIT=1. (Wrapper cannot download Gradle in this sandbox.)
2. Local Gradle 9.9.4 `tasks --no-daemon`: first failed with
   `Could not connect to the Gradle daemon` — fixed by
   `GRADLE_OPTS=-Djava.net.preferIPv4Stack=true` (localhost resolves ::1
   first; daemon listens on 127.0.0.1). Then, with proxy systemProps +
   toolchain truststore in the daemon JVM:
   ```
   FAILURE: Build failed with an exception.
   * Where: Settings file '.../kotlin-project/settings.gradle.kts' line: 10
   * What went wrong:
   Plugin [id: 'software.morphe.patches', version: '2.3.1'] was not found
   ... could not resolve plugin artifact
   'software.morphe.patches:software.morphe.patches.gradle.plugin:2.3.1'
   Searched in: Gradle Central Plugin Repository, Google
   BUILD FAILED
   ```
   `--info` showed: `I/O exception (java.net.SocketException) ... Connection
   reset` via the egress proxy to plugins.gradle.org:443. The plugin POM
   itself exists (curl via proxy: HTTP 200).
3. Root cause proven with a plain Java socket to the egress proxy; the
   sandbox replies instead of the proxy:
   ```
   muse: Other TCP connections is turned off for this assistant. To allow
   it, ask the user to open Muse settings -> Permissions -> Direct network
   protocols and switch other_tcp from Deny to Ask.
   ```
   So Java/Gradle has **no direct TCP** in this sandbox; dependency
   download is impossible here regardless of proxy/truststore settings.
   This is an environment limit, not a project error: settings script
   parsed and reached plugin resolution (line 10). A real build needs
   either that permission switched to Ask, a machine with network, or CI
   (draft workflow provided). No `.mpp` was produced locally; do not claim
   the Gradle build is verified.

## Stock APKs for test-patching (7 apps, aapt-verified 24 Dec)

| App | Package | Version (code) | Stock path | Form |
|---|---|---|---|---|
| Brave | `com.brave.browser` | 1.102.72 (430207204) | `~/workspace/brave-1.102.72-patches/BraveMonoarm64-1.102.72.apk` (381,204,893 B); also `Bravearm64Universal-1.102.72.apk` (224,229,718 B) | single APK, sdk 29 |
| Vivaldi | `com.vivaldi.browser` | 8.3.4192.96 (541920096) | `~/workspace/vivaldi-patches/Vivaldi.8.3.4192.96_arm64-v8a.apk` (360,810,971 B) | single APK |
| 1DM | `idm.internet.download.manager` | 21.0 (30271); also 20.0 (30257) | `~/workspace/idm-patches/stock/1DM-21.0-arm64-stock.zip` (137,010,087 B; base `work/splits/1DM-21.0.apk` + config.arm64_v8a/xxhdpi); 20.0: `~/workspace/idm-patches/stock20/1DM-20.0-arm64-stock.zip`, base `stock20/splits/1DM-20.0.apk` | split zip |
| ADM | `com.dv.adm` | 14.0.44 (140044) | `~/workspace/your_files/adm-patches/ADM-14.0.44-arm64-stock.zip` (46,451,116 B; base `~/workspace/adm-patches/work/arm64/ADM-14.0.44.apk` + arm64/xxhdpi/en splits) | split zip |
| ARY PLUS | `com.release.arylive` | 3.8.3 (183) | `~/workspace/ary-patches/stock/ARY-PLUS-3.8.3.apk` (53,403,445 B) | single APK |
| Beeper | `com.beeper.android` | 4.70.2 (1744169600) | `~/workspace/beeper-patches/com.beeper.android@4.70.2@arm64-v8a.xapk` (207,853,382 B; base `extracted-4.70.2/com.beeper.android.apk` + splits) | xapk |
| Video Downloader | `video.downloader.videodownloader` | 2.8.0 (180) | `~/workspace/video-downloader-patches/stock/Video-Downloader-2.8.0-arm64.apks` (47,274,745 B; base `stock/extracted-2.8.0-arm64/Video_Downloader-2.8.0.apk` + arm64/xxhdpi splits); copy in `your_files/video-downloader-patches/` | apks |

Note: patched test outputs also exist beside several stocks (e.g.
`Vivaldi-8.3.4192.96-patched-*-test.apk`, `runs/*/defaults.apk`) — do not
mistake them for stock. Test-patch the base APK (split apps: base only
proves fingerprints/bytecode, per previous build reports).

## Patcher CLI used previously

- Compile-time: `toolchain/morphe-patcher-2.9.1.jar` (+ `patcher-api.jar`)
  on the kotlinc/javac classpath in the hand-rolled builds.
- Test-patch: `toolchain/morphe-desktop-2.8.0-all.jar` (Morphe Desktop
  2.8.0), from `build.sh`/`build-bundle.sh` in each app dir:
  ```sh
  TC=~/workspace/brave-1.102.72-patches/toolchain
  java -jar "$TC/morphe-desktop-2.8.0-all.jar" list-patches --patches "$MPP" -p -v
  java -jar "$TC/morphe-desktop-2.8.0-all.jar" patch -p "$MPP" [patch selection flags] \
      -o "$OUT.apk" "$STOCK_BASE.apk"   # no --force, no continue-on-error
  ```
  Defaults run = no selection flags; exclusive runs select one patch.
  Verify `Applied:` count in the log = expected, 0 failures.
