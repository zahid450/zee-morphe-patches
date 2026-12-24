<p align="center">
  <img src="assets/banner.svg" alt="Zee Morphe Patches" width="100%">
</p>

> **v1.1.0 — integrated distribution bundle.** Add this repository once as a Morphe source; Morphe Manager downloads `patches-1.1.0.mpp` (160 patches across seven apps). Standalone per-app bundles remain available as fallback downloads. Per-app runtime testing was performed on an arm64-v8a Android 16 device; the integrated bundle has patch-time verification, which is distinct from integrated-bundle runtime verification.


<p align="center">
  <a href="https://github.com/zahid450/zee-morphe-patches/releases/latest"><img alt="Release" src="https://img.shields.io/github/v/release/zahid450/zee-morphe-patches?style=for-the-badge&logo=github"></a>
  <a href="https://github.com/zahid450/zee-morphe-patches/releases"><img alt="Downloads" src="https://img.shields.io/github/downloads/zahid450/zee-morphe-patches/total?style=for-the-badge&logo=github"></a>
  <a href="https://github.com/zahid450/zee-morphe-patches/stargazers"><img alt="Stars" src="https://img.shields.io/github/stars/zahid450/zee-morphe-patches?style=for-the-badge&logo=github"></a>
  <img alt="Last commit" src="https://img.shields.io/github/last-commit/zahid450/zee-morphe-patches?style=for-the-badge&logo=github">
  <a href="LICENSE"><img alt="License GPL-3.0" src="https://img.shields.io/badge/License-GPL--3.0-blue?style=for-the-badge"></a>
  <a href="https://morphe.software"><img alt="Morphe" src="https://img.shields.io/badge/Morphe-Patches-8B5CF6?style=for-the-badge"></a>
</p>

<p align="center">
  <a href="#-about">About</a> •
  <a href="#-add-to-morphe">Add to Morphe</a> •
  <a href="#-patches-list">Patches List</a> •
  <a href="#-how-to-install">Install</a> •
  <a href="#-faq">FAQ</a> •
  <a href="#-troubleshooting">Troubleshooting</a> •
  <a href="#-contributing">Contributing</a> •
  <a href="#-credits">Credits</a> •
  <a href="#-license">License</a>
</p>

---

## ❓ About

Personal Morphe patch collection by **Zee** (zahid450), built and audited with AI assistance, shared publicly so others can benefit. Privacy, speed and ad-blocking patches for the apps below. **No root needed.**

> [!IMPORTANT]
> **Verified on my arm64-v8a android 16 device.** Build/patch-time success is not runtime success — every release states exactly what was verified. Test in a clone first if an app matters to you.

> [!NOTE]
> This repository's primary distribution is the **integrated Morphe source** (`patches-1.1.0.mpp`, 160 patches). Standalone per-app bundles remain in [`bundles/`](bundles/) and the [latest release](https://github.com/zahid450/zee-morphe-patches/releases/latest) as fallback downloads. The complete Kotlin/Gradle patch source is now published in `patches/` and `extensions/`; some runtime extension `.mpe` files remain prebuilt upstream binaries, documented in [`PREBUILT.md`](PREBUILT.md).

## ✨ Highlights

- 🛡️ **Hard privacy** — telemetry/tracking blocks, anti-fingerprinting, sensor & Battery Status API guards
- 🚫 **Ad-blocking** — banners, interstitials, sticky ads, consent walls, anti-adblock wall content restore
- ⚡ **Speed** — debloat, no preload/prediction, parallel downloading, real 64-part progressive splitting
- 🎨 **Customisation** — custom theme/branding, external downloader, userscripts for Brave
- 🔍 **Audited** — hooks, registers, fingerprints and callers verified; no-op patches removed, not hidden

## 🚀 Add to Morphe

<p align="center">
  <a href="https://morphe.software/add-source?github=zahid450/zee-morphe-patches&name=Zee%20Morphe%20Patches">
    <img src="assets/add-to-morphe.svg" alt="Add to Morphe" width="480">
  </a>
</p>

Open the link on the phone that runs Morphe Manager. Morphe asks before adding anything.

Manual add: Morphe Manager → **Sources** → **+** → **Remote** → paste:

```text
https://github.com/zahid450/zee-morphe-patches
```

## 🩹 Patches list

> **[Latest release](https://github.com/zahid450/zee-morphe-patches/releases/latest)** · `main` · **7 bundles** across **7 apps**

| # | App | Bundle | Version | Patches | 🎯 Target version |
|---|---|---|---|---|---|
| 1 | **Brave** | `Zee-Brave-2.0.7.mpp` | 2.0.7 | 92 (59 default ON, 60 with selection) | Brave 1.102.72 Monoarm64 |
| 2 | **Vivaldi** | `Zee-Vivaldi-1.1.1.mpp` | 1.1.1 | 40 (23 default ON) | Vivaldi 8.3.4192.96 arm64 |
| 3 | **1DM** | `Zee-IDM-1.0.3.mpp` | 1.0.3 | Ads off, 64 parts, 32 simultaneous | 1DM 20.0 / 21.0 arm64 |
| 4 | **ADM** | `Zee-ADM-1.0.2.mpp` | 1.0.2 | Ads off, 64 connections | See release notes |
| 5 | **ARY PLUS** | `Zee-ARY-PLUS-1.0.1.mpp` | 1.0.1 | 3 (all default ON) | ARY PLUS 3.8.3 |
| 6 | **Beeper** | `Zee-Beeper-1.1.1.mpp` | 1.1.1 | Merged bundle | Beeper |
| 7 | **Video Downloader** | `Zee-Video-Downloader-1.1.1.mpp` | 1.1.1 | Merged bundle | 2.8.0 arm64 |

<details>
<summary><b>📦 Brave — what's inside</b></summary>

Hard privacy/anti-fingerprinting, debloat, telemetry/tracking blocks (including native tracking-server block, ON), Battery Status API block, anti-adblock wall content restore, custom theme + Surface uses background, external downloader selection included in the release. Clone Package stays OFF — select it in one bundle only if you build a clone.

</details>

<details>
<summary><b>📦 Vivaldi — what's inside</b></summary>

Tier 1 privacy/speed prefs (HTTPS-First, Hard Privacy, WebRTC leak protection, Secure DNS with 8 unfiltered DoH, parallel downloading, autoplay off) + Tier 2 spoofs/permissions. Sync login blocked at Java level. Experimental native-host patches OFF by default — clone-test one at a time.

</details>

<details>
<summary><b>📦 1DM / ADM — what's inside</b></summary>

Real 64-part progressive splitting (16 → 32 → 64, device-confirmed), ads and promos removed, 32 simultaneous downloads in 1DM. Server connection limits and small files can still reduce actual parts.

</details>

<details>
<summary><b>📦 ARY PLUS — what's inside</b></summary>

PairIP bypass, hide ads (banner/native/interstitial/sticky/consent), custom branding (Original by default). Independent implementation from dex/resource audit. Unselect universal duplicate patches for this app.

</details>

<details>
<summary><b>📦 Beeper / Video Downloader — what's inside</b></summary>

Merged bundles, device-verified working. Video Downloader: YouTube is blocked by the service — accepted, not a patch fault.

</details>

## 🧰 Userscripts

In [`userscripts/`](userscripts/) for Brave's built-in Userscripts tab:

| Script | What it does |
|---|---|
| `anti-anti-adblock.user.js` | General anti-anti-adblock layer — bait alive, fake ad globals, wall/backdrop removal |
| `anti-adblock-wall.user.js` | Removes anti-adblock walls and unhides content |
| `move2link-siendu-cleaner.user.js` | Targeted cleaner for move2link/siendu flows — ads, popunders, redirect traps, black-screen backdrop |

## 📲 How to install

1. Install [Morphe Manager](https://morphe.software) on your Android device.
2. Tap **Add to Morphe** above to use the integrated source. Alternatively, download a standalone per-app `.mpp` from the [latest release](https://github.com/zahid450/zee-morphe-patches/releases/latest) and import it as a local source.
3. Get a clean, supported version of the target app (exact versions in the table). **Never patch an already-patched APK.**
4. Select the patches — defaults are the tested set — then patch and install. Uninstall the original first unless you patch a clone, because the signature changes.
5. Keep the bundle file: updating a patched app means patching the new stock version again.

## ❔ FAQ

<details>
<summary><b>Do I need root?</b></summary>

No. Morphe patches the APK on-device and you install the result like any app.

</details>

<details>
<summary><b>Why per-app bundles instead of one?</b></summary>

The integrated source is the primary option and combines patches for all seven supported apps. Standalone per-app bundles are retained as fallback downloads for users who prefer to import only one app's patches.

</details>

<details>
<summary><b>Which app version should I patch?</b></summary>

The exact target version in the table. Other versions may fail fingerprint matching — that failure is intentional, it stops a broken patch from being applied silently.

</details>

<details>
<summary><b>Will my data survive?</b></summary>

Patching changes the signature, so installing over the original usually fails. Back up, uninstall the original, install the patched build — or patch a clone and keep both.

</details>

<details>
<summary><b>Can server-side features be unlocked?</b></summary>

No. Anything validated on a server (cloud sync, server-checked subscriptions) cannot be bypassed by a client-side patch.

</details>

## 🛠️ Troubleshooting

| Problem | What to do |
|---|---|
| Fingerprint mismatch | Wrong app version or already-patched APK. Use clean stock at the target version. |
| App crashes on open | Test defaults only in a clone. Note which extra patches were ON. |
| Ads still show | Check the app's own bundle is selected and universal duplicates are OFF. |
| Black screen on a download site | Test one relevant userscript at a time. The general and wall scripts overlap on many sites; use the Move2Link cleaner only on its supported domains. If the site still fails, disable the scripts and test Shields settings for that site separately. |
| Still stuck | [Open an issue](https://github.com/zahid450/zee-morphe-patches/issues/new/choose) with app version, bundle version, selected patches and a crash log. |

## 🤝 Contributing

Bug reports and patch requests are welcome via [Issues](https://github.com/zahid450/zee-morphe-patches/issues/new/choose). Please include the app name, package name, exact app version and what you expected vs. what happened. Before requesting a patch, check whether the feature is validated server-side — those cannot be patched.

## ⭐ Support

If these patches helped you, **star this repo** ⭐ — it helps other users find it. Sharing the Add-to-Morphe link helps too.

## 🔨 Build from source

```sh
./gradlew :patches:buildAndroid
# bundle: patches/build/libs/patches-1.2.0.mpp
```

Requires JDK 21 and the Android SDK; CI (`.github/workflows/build.yml`) builds the bundle on every push and uploads it as an artifact. Patch source is complete (321 Kotlin files, 160 patches / 105 default ON); some runtime extension `.mpe` files are still prebuilt upstream binaries — see [`PREBUILT.md`](PREBUILT.md) for the honest inventory and [`docs/migration/integration-1.2.0.md`](docs/migration/integration-1.2.0.md) for the verification record. A source-built bundle is only released after test-patching all 7 stock apps (defaults, no `--force`) and device testing.

## 🙏 Credits

Built by studying how existing Morphe/ReVanced patch creators solved the same problems, with credit to those creators and to the Morphe project. Page structure learned from community patch repos (darkbyteprojects, iAmGodKiller, byehi98, RashKash103, MorpheApp, ReVanced) — no text or images copied. Where a method was learned from a working upstream patch, it was re-implemented and re-verified against the target app rather than copied blindly.

## ⚠️ Disclaimer

Not affiliated with Brave, Vivaldi, 1DM, ADM, ARY, Beeper, Morphe, or any app maker. Patch only apps you have the right to modify, at your own risk. No stock APKs are distributed here.

## 📜 License

[GPL-3.0](LICENSE), consistent with the Morphe ecosystem.
