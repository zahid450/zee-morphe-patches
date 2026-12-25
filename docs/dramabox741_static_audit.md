# DramaBox 7.4.1 — static fingerprint and stability audit

- XAPK: `DramaBox - Stream Drama Shorts_7.4.1_APKPure.xapk`
- XAPK SHA-256: `874ca0da959e2ea1fe302ef0bf2619d952b898ca94d8453baa41ccfb1b42ff77`
- Archive test: **PASS**
- APK splits: 3
- DEX files in base APK: 9
- Total parsed class definitions: 51999

## Inner APK ZIP integrity

| Split APK | ZIP integrity |
|---|---|
| com.storymatrix.drama.apk | PASS |
| config.arm64_v8a.apk | PASS |
| config.xxhdpi.apk | PASS |

## DEX integrity checks

| DEX | Classes | Adler-32 | SHA-1 |
|---|---:|---|---|
| audience_network_classes.dex | 3425 | PASS | PASS |
| classes.dex | 8435 | PASS | PASS |
| classes2.dex | 150 | PASS | PASS |
| classes3.dex | 6888 | PASS | PASS |
| classes4.dex | 9550 | PASS | PASS |
| classes5.dex | 7975 | PASS | PASS |
| classes6.dex | 8299 | PASS | PASS |
| classes7.dex | 4572 | PASS | PASS |
| classes8.dex | 2705 | PASS | PASS |

## Previous patch fingerprint comparison

| Previous expected fingerprint | 7.4.1 result | Actual definition |
|---|---|---|
| `UserInfo.isVip()Z` | **Exact match** | `isVip(): Z` |
| `LoginResult.isVip()Z` | **Exact match** | `isVip(): Z` |
| `Record.isVipType()Z` | **Exact match** | `isVipType(): Z` |
| `SubInfoList.isVip()Z` | **Descriptor mismatch** | `isVip(): Ljava/lang/Integer;` |
| `SplashAdShowConfig.isVIP()Z` | **Class/method missing** | `No method definition in APK` |

## Verified model-method signatures

### `Chapter`
- `getChapterType(): Ljava/lang/Integer;` in `classes5.dex`
- `getChargeChapter(): Ljava/lang/Boolean;` in `classes5.dex`
- `getLockUi(): Ljava/lang/Integer;` in `classes5.dex`
- `isCharge(): Ljava/lang/Integer;` in `classes5.dex`
- `isPay(): Ljava/lang/Integer;` in `classes5.dex`
### `ChapterBean`
- `isCharge(): I` in `classes5.dex`
- `getPrice(): Ljava/lang/String;` in `classes5.dex`
### `ChapterInfo`
- `getChapterType(): Ljava/lang/Integer;` in `classes5.dex`
- `getChargeChapter(): Z` in `classes5.dex`
- `getPayChapterNum(): Ljava/lang/Integer;` in `classes5.dex`
### `ChapterList`
- `isVip(): Ljava/lang/Integer;` in `classes5.dex`
### `ChapterListBeanKt`
- `isFree(Lcom/lib/data/ChapterBean;): Z` in `classes5.dex`
### `ChapterVo`
- `getChapterType(): I` in `classes5.dex`
- `getChargeChapter(): Z` in `classes5.dex`
- `isCharge(): I` in `classes5.dex`
### `Record`
- `isVipType(): Z` in `classes5.dex`
### `Section`
- `isFree(): Ljava/lang/Integer;` in `classes5.dex`
### `SectionKt`
- `needPay(Lcom/lib/data/Select;): Z` in `classes5.dex`
### `SectionUnlockStatus`
- `getValue(): I` in `classes5.dex`
### `SubInfoList`
- `isVip(): Ljava/lang/Integer;` in `classes5.dex`
### `UnlockData`
- `isVipTheater(): Ljava/lang/Integer;` in `classes5.dex`
### `UnlockStatus`
- `getValue(): I` in `classes5.dex`

## Why the old implementation is unsafe to carry forward

- It uses a return-type assumption of primitive Boolean (`Z`) for several model methods that now return boxed `Integer` or other types.
- `SubInfoList.isVip()` is `Ljava/lang/Integer;`, not `Z`.
- `SplashAdShowConfig` class from the previous explicit list is absent from this APK.
- Some old candidate names are present only with parameters (e.g. `SectionKt.needPay(Select):Z`, `ChapterListBeanKt.isFree(ChapterBean):Z`), while the old fallback skips every non-empty parameter list.
- `UnlockStatus` and `SectionUnlockStatus` are enum-like types exposing `getValue():I`; the old assumed `unlockStatus`/`lockStatus` methods are absent.
- The fallback discovers classes through loose string markers and edits methods by name/return type. That is not a safe fingerprint and can affect unintended classes.

## Runtime/build verification boundary

- Static DEX parsing: **completed**.
- APK/XAPK archive integrity and DEX header checks: recorded above.
- Gradle patch compilation: **not run** (Android/Gradle build toolchain and source checkout are not present in this container).
- Install/launch/playback/crash tests on Android: **not run** (`adb`/emulator are unavailable).
- No repository files were changed and no patch bundle was published.

## Morphe repository source cross-check

The current `main` source was also read through the connected GitHub repository:

- Main commit inspected: `cea14cbaa28faef55cbcdfa97ccb14b86fe381fb`
- Patch source: `patches/src/main/kotlin/app/zee/patches/com.storymatrix.drama/UnlockPremium.kt` (blob `9e7ceb5b05b824236e0511a9d66a02bcb498c54f`)
- Compatibility source: `patches/src/main/kotlin/app/zee/patches/com.storymatrix.drama/DramaBoxCompatibility.kt` (blob `ed2b75fc54fd6504fcf55d0b2641159e7ffa49c9`)
- Current compatibility targets remain `7.0.0`, `6.9.3` (experimental), and `6.4.0` (experimental). **7.4.1 is not listed.**
- Repository implementation uses the `patch(...)` DSL, whereas the uploaded older file uses `bytecodePatch(...)`. The risky broad name-based discovery and silent exception handling are still present in the current repository implementation.
- No repository files or branches were changed.

## Diagnostic source supplied

`DramaBox741ApiAudit.kt` is a diagnostic-only Morphe patch for version 7.4.1. It resolves 21 exact class/method descriptors and performs no bytecode edits. It is set to `default = false` and has a separate experimental compatibility target so it does not mark the existing unlock patch as compatible.

The diagnostic source is **not a replacement for Unlock Premium** and does not unlock subscription content. It is provided to check whether Morphe's own fingerprint resolver sees the same method signatures found by the static DEX parser.

## Test results

- Static audit tests: **9 passed**.
- Tests cover XAPK ZIP integrity, all three embedded APK ZIPs, nine DEX signatures/checksums, stale old fingerprints, method descriptors, parameterized methods, and absence of broad mutation APIs in the diagnostic patch.
- Tests do not compile the Kotlin diagnostic source and do not execute Morphe's patcher.
