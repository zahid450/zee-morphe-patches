# Android ARM64 verification queue

Generated from the current main branch patch catalogue v2.2.0. This is an inventory, not a test-result report.

- App-specific packages: 61
- Patch definitions in catalogue: 262
- Universal patch definitions: 34
- Test status starts as NOT STARTED. A previous physical-device test is historical evidence and does not automatically pass the current integrated bundle.
- Order: ADM first, 1DM second, then high-coverage browser/messaging/downloader apps, then the remaining packages.

| Order | App | Package ID | Patches | Default ON/OFF | Target versions recorded | ABI hints | Status |
|---:|---|---|---:|---:|---|---|---|
| 1 | ADM | com.dv.adm | 3 | 3/0 | 14.0.44 | ARM64_V8A | QUEUED — first app |
| 2 | 1DM | idm.internet.download.manager | 2 | 2/0 | 20.0, 21.0 | ARM64_V8A | NOT STARTED |
| 3 | Brave Private Web Browser, VPN | com.brave.browser | 68 | 55/13 | 1.102.72 | not specified | NOT STARTED |
| 4 | Vivaldi Browser - Fast & Safe | com.vivaldi.browser | 38 | 23/15 | 8.3.4192.96 | not specified | NOT STARTED |
| 5 | Beeper | com.beeper.android | 10 | 6/4 | 4.70.2 | ARM64_V8A, ARMEABI_V7A, X86, X86_64 | NOT STARTED |
| 6 | Video Downloader | video.downloader.videodownloader | 10 | 9/1 | 2.8.0 | ARM64_V8A | NOT STARTED |
| 7 | Adobe Lightroom | com.adobe.lrmobile | 3 | 3/0 | 12.0.0, 12.0.02, 12.0.11, 9.1.1 | not specified | NOT STARTED |
| 8 | Adobe Photoshop | com.adobe.photoshop.retail | 1 | 1/0 | 1.7.0, 1.7.0.2322 | not specified | NOT STARTED |
| 9 | Adobe Premiere | com.adobe.premiere | 1 | 1/0 | 26.3.0, 26.4.1, 26.5.0 | not specified | NOT STARTED |
| 10 | Arc Player | com.videoplayer.arcplayer | 1 | 1/0 | 1.3.4 | not specified | NOT STARTED |
| 11 | ARY PLUS | com.release.arylive | 3 | 3/0 | 3.8.3 | ARM64_V8A, ARMEABI_V7A, X86, X86_64 | NOT STARTED |
| 12 | Audio Editor | audioeditor.musiceditor.soundeditor.songeditor | 1 | 1/0 | 2.01.64.0916, 2.01.65.1014 | not specified | NOT STARTED |
| 13 | Brave Beta | com.brave.browser_beta | 4 | 2/2 | not specified | not specified | NOT STARTED |
| 14 | Brave Nightly | com.brave.browser_nightly | 4 | 2/2 | not specified | not specified | NOT STARTED |
| 15 | Calendar | calendar.agenda.calendarplanner.agendaplanner | 1 | 1/0 | 2.07.34.0918, 2.07.37.1026 | not specified | NOT STARTED |
| 16 | Call Filter | callfilter.app | 1 | 1/0 | 1.50.0, 1.50.1, 1.50.2 | not specified | NOT STARTED |
| 17 | Camera Opus Companion | pl.mobimax.cameraopus | 2 | 2/0 | 1.2.21 | not specified | NOT STARTED |
| 18 | Days Matter | com.clover.daysmatter | 1 | 1/0 | 2.0.57 | not specified | NOT STARTED |
| 19 | Device Info | com.liuzh.deviceinfo | 1 | 1/0 | v3.2.3.0 | not specified | NOT STARTED |
| 20 | DramaBox 7.4.1 API Audit | com.storymatrix.drama | 2 | 1/1 | 6.4.0, 6.9.3, 7.0.0, 7.4.1 | not specified | NOT STARTED |
| 21 | DramaWave | com.dramawave.app | 1 | 1/0 | 2.0.51, 2.0.61, 2.0.70 | not specified | NOT STARTED |
| 22 | Duolingo | com.duolingo | 4 | 4/0 | 6.105.0, 6.106.0, 6.106.7 | not specified | NOT STARTED |
| 23 | ESET Mobile Security | com.eset.ems2.gp | 1 | 1/0 | 12.0.17.0 | not specified | NOT STARTED |
| 24 | Finch | com.finch.finch | 2 | 1/1 | 3.72.0, 3.73.0, 3.73.235 | not specified | NOT STARTED |
| 25 | HiTV | com.captha.didymoi | 2 | 2/0 | 2.1.1, 4.3.0 | not specified | NOT STARTED |
| 26 | Hongguo | com.phoenix.read | 3 | 1/2 | 7.4.5.69, 7.4.7, 7.4.7.32 | not specified | NOT STARTED |
| 27 | Huanxiu Sleep | com.huanxiu.HXAweme | 1 | 1/0 | 3.14.8 | not specified | NOT STARTED |
| 28 | iDrama | com.gooddrama.idrama | 1 | 1/0 | 1.36.3, 1.36.4, 1.36.5 | not specified | NOT STARTED |
| 29 | InShot | com.camerasideas.instashot | 2 | 2/0 | 2.214.1539, 2.230.1545, 2.238.1550, 2.240.1552, 2.243.1555 | not specified | NOT STARTED |
| 30 | Knowunity | de.knowunity.app | 1 | 1/0 | 6.48.5, 6.49.4, 6.49.5, 6.49.6 | not specified | NOT STARTED |
| 31 | MagoVideo | mobi.charmer.magovideo | 1 | 1/0 | 5.7.1 | not specified | NOT STARTED |
| 32 | Mangra - Manga Translator | com.basel.mangra | 1 | 1/0 | 1.5, 1.7 | not specified | NOT STARTED |
| 33 | MiXplorer | com.mixplorer | 4 | 0/4 | 6.71.10, 6.71.12, 6.71.14, 6.71.15 | not specified | NOT STARTED |
| 34 | Mouse Jiggler | be.mm.mouse_jiggler | 1 | 1/0 | 1.0.92, 1.0.93, 1.0.94 | not specified | NOT STARTED |
| 35 | Music Pitcher Radio | com.appums.music_pitcher_radio | 1 | 1/0 | 1.43 | not specified | NOT STARTED |
| 36 | Music Player | mymusic.offlinemusicplayer.mp3player.playmusic | 1 | 1/0 | 1.02.165.0923, 1.02.170.1026 | not specified | NOT STARTED |
| 37 | MX Player Pro | com.mxtech.videoplayer.pro | 1 | 1/0 | 1.93.4 | not specified | NOT STARTED |
| 38 | My Diary | mydiary.journal.diary.diarywithlock.diaryjournal.secretdiary | 1 | 1/0 | 1.04.16.0813, 1.04.17.0918, 1.04.19.1027 | not specified | NOT STARTED |
| 39 | My Drama | com.dashdramas | 1 | 1/0 | 1.81.0, 1.82.0, 1.86.0, 1.87.0 | not specified | NOT STARTED |
| 40 | Nova Launcher | com.teslacoilsw.launcher | 2 | 2/0 | 7.0.58, 8.0.8, 8.8.8 | not specified | NOT STARTED |
| 41 | Photex Companion | pl.mobimax.photex | 2 | 1/1 | not specified | not specified | NOT STARTED |
| 42 | PhotoApp | com.scaleup.photofx | 1 | 1/0 | 2.8.1 | not specified | NOT STARTED |
| 43 | Photoshop Express | com.adobe.psmobile | 1 | 1/0 | 18.5.0, 18.5.45 | not specified | NOT STARTED |
| 44 | Polarr | photo.editor.polarr | 1 | 0/1 | 6.12.0 | not specified | NOT STARTED |
| 45 | Pou | me.pou.app | 2 | 2/0 | 1.4.139 | not specified | NOT STARTED |
| 46 | ReelShort | com.newleaf.app.android.victor | 1 | 1/0 | 4.1.90, 4.2.00, 4.2.20, 4.2.60 | not specified | NOT STARTED |
| 47 | Remini | com.bigwinepot.nwdn.international | 1 | 0/1 | not specified | not specified | NOT STARTED |
| 48 | Ringtone Maker: Music Cutter | ringtonemaker.musiccutter.customringtones.freeringtonemake | 1 | 1/0 | 1.01.99.0909 | not specified | NOT STARTED |
| 49 | Screen Translate | com.spaceship.screen.textcopy | 2 | 2/0 | 7.3.00961, 7.3.10123, 7.5.00112, v7.3.00961, v7.3.10123 (+1 more) | not specified | NOT STARTED |
| 50 | SideMe | com.sideme | 2 | 1/1 | 1.19.5 | not specified | NOT STARTED |
| 51 | SofaScore | com.sofascore.results | 2 | 0/2 | 26.09.21, 26.11.09 | not specified | NOT STARTED |
| 52 | Telegram | org.telegram.messenger | 2 | 2/0 | 13.3.0, 13.4.4, 13.4.5, 13.4.6 | not specified | NOT STARTED |
| 53 | TikTok | com.zhiliaoapp.musically | 2 | 2/0 | 47.4.3 | not specified | NOT STARTED |
| 54 | To-Do List | todolist.scheduleplanner.dailyplanner.todo.reminders | 1 | 1/0 | 1.02.94.0925, 1.03.38.0924, 1.03.41.1022 | not specified | NOT STARTED |
| 55 | TrebEdit | com.teejay.trebedit | 1 | 1/0 | 3.6.7 | not specified | NOT STARTED |
| 56 | Video Guru | videoeditor.videomaker.videoeditorforyoutube | 1 | 1/0 | 1.371.93, 1.621.196 | not specified | NOT STARTED |
| 57 | VivaCut | com.quvideo.vivacut | 1 | 1/0 | 3.9.9 | not specified | NOT STARTED |
| 58 | Voice Changer | voicechanger.voiceeffects.soundeffects.voiceavatar | 1 | 1/0 | 1.02.111.0915, 1.02.112.1013 | not specified | NOT STARTED |
| 59 | Wearfit Pro | com.wakeup.howear | 1 | 1/0 | 5.5.83, 5.6.22, hw_5.6.22 | not specified | NOT STARTED |
| 60 | WhatsApp | com.whatsapp | 20 | 11/9 | 2.26.42.70, 2.26.43.72, 2.26.43.74, 2.26.43.75, 2.26.43.76 (+7 more) | not specified | NOT STARTED |
| 61 | 记账助手 | com.chenupt.money | 1 | 1/0 | 3.16.0 | not specified | NOT STARTED |

## Separate universal-patch campaign

There are 34 universal patch definitions. They are not automatically combined with each app run. Each universal patch will be assessed individually for its exact manifest, permission, certificate, privacy, networking, and runtime impact, then tested against a selected compatible test APK.

## Evidence requirements for each app

1. Exact stock APK/split package identity: package ID, version name, version code, file type, signer and SHA-256.
2. The guest must report Android API 36 and either primary ABI arm64-v8a (native ARM64), or primary ABI x86_64 with arm64-v8a present in the ABI list (ARM64 translation). Reports must label which mode actually ran; translation is never a native ARM64 pass.
3. Every eligible app-specific patch is run individually, with strict version compatibility, fingerprint uniqueness validation, and Android SDK DEX/APK verification.
4. The generated APK is installed/launched in the ARM64 guest, with app-scoped logcat captured.
5. The app's default-enabled combination is run separately.
6. Feature-level acceptance checks are recorded separately; install/launch alone is not a feature pass.

## First target details

ADM package ID: com.dv.adm. Target: 14.0.44 / code 140044 / APKS / ARM64_V8A. Its three patches are ADM: Disable ads, ADM: Increase connection limits, and Disable rating prompts. Testing needs the exact original stock APKS/APK file and its independently obtained SHA-256.

