# App version fingerprinting audit — 26 Dec 2026

Scope: non-premium patches only. Premium/VIP/subscription-unlock patches were NOT updated, verified or test-patched; they are listed as skipped.

Main audited: cea14cb, 261 patches in patches-list.json (version 2.1.9).

## Non-premium apps: declared versions

| App | Package | Declared versions | Non-premium patches |
|---|---|---|---|
| 1DM | idm.internet.download.manager | 20.0, 21.0 | 2 |
| ADM | com.dv.adm | 14.0.44 | 3 |
| ARY PLUS | com.release.arylive | 3.8.3 | 3 |
| Adobe Lightroom | com.adobe.lrmobile | 12.0.0, 12.0.02, 12.0.11, 9.1.1 | 2 |
| Beeper | com.beeper.android | 4.70.2 | 9 |
| Brave Beta | com.brave.browser_beta | None | 4 |
| Brave Nightly | com.brave.browser_nightly | None | 4 |
| Brave Private Web Browser, VPN | com.brave.browser | 1.102.72 | 68 |
| Camera Opus Companion | pl.mobimax.cameraopus | 1.2.21 | 1 |
| Duolingo | com.duolingo | 6.105.0, 6.106.0, 6.106.7 | 3 |
| Finch | com.finch.finch | 3.72.0, 3.73.0, 3.73.235 | 1 |
| HiTV | com.captha.didymoi | 2.1.1, 4.3.0 | 1 |
| Hongguo | com.phoenix.read | 7.4.5.69, 7.4.7, 7.4.7.32 | 2 |
| InShot | com.camerasideas.instashot | 2.214.1539, 2.230.1545, 2.238.1550, 2.240.1552, 2.243.1555 | 1 |
| MiXplorer | com.mixplorer | 6.71.10, 6.71.12, 6.71.14, 6.71.15 | 4 |
| Nova Launcher | com.teslacoilsw.launcher | 7.0.58, 8.0.8, 8.8.8 | 1 |
| Photex Companion | pl.mobimax.photex | None | 1 |
| Screen Translate | com.spaceship.screen.textcopy | 7.3.00961, 7.3.10123, 7.5.00112, v7.3.00961, v7.3.10123, v7.5.00112 | 1 |
| SofaScore | com.sofascore.results | 26.09.21, 26.11.09, None | 1 |
| Telegram | org.telegram.messenger | 13.3.0, 13.4.4, 13.4.5, 13.4.6 | 1 |
| TikTok | com.zhiliaoapp.musically | 47.4.3 | 2 |
| Video Downloader | video.downloader.videodownloader | 2.8.0 | 9 |
| Vivaldi Browser - Fast & Safe | com.vivaldi.browser | 8.3.4192.96 | 38 |
| WhatsApp | com.whatsapp | 2.26.42.70, 2.26.43.72, 2.26.43.74, 2.26.43.75, 2.26.43.76, 2.26.44.70, 2.26.45.93, 2.26.45.99, 2.26.46.0, 2.26.46.82, 2.26.47.82, 2.26.48.72 | 20 |

## Fix applied on this branch

- Brave Beta / Brave Beta APKM / Brave Nightly / Brave Nightly APKM (dh6k BraveCompatibility.kt) declared `AppTarget(version = null, isExperimental = true)`, so the NTP four-column and Startup Performance patches showed for ANY Beta/Nightly version. Nightly target surface is documented in-source as confirmed on 1.98.21, so Nightly/APKM are now pinned to 1.98.21 (experimental). Beta has no verified target APK/version in the repo, so the Beta compatibilities were removed rather than inventing a version; re-add when a Beta APK is verified.
- No other non-premium fingerprint was changed: no newer target APKs for the other apps are present in the workspace, and fingerprints must come from actual APKs, never invented. Declared versions above are the audit baseline; updating them needs the new stock APK per app.

## Skipped premium/VIP/subscription-unlock patches (not touched)

- Adobe Lightroom (com.adobe.lrmobile): Unlock Lightroom Premium
- Adobe Photoshop (com.adobe.photoshop.retail): Unlock Photoshop Premium
- Adobe Premiere (com.adobe.premiere): Unlock Premiere Premium
- Arc Player (com.videoplayer.arcplayer): Unlock Premium Features
- Audio Editor (audioeditor.musiceditor.soundeditor.songeditor): Unlock Premium Features
- Beeper (com.beeper.android): Enable Premium
- Calendar (calendar.agenda.calendarplanner.agendaplanner): Unlock Premium Features
- Call Filter (callfilter.app): Unlock Premium
- Camera Opus Companion (pl.mobimax.cameraopus): Unlock Premium (Experimental)
- Days Matter (com.clover.daysmatter): Unlock Pro Features
- Device Info (com.liuzh.deviceinfo): Unlock Pro Features
- DramaBox (com.storymatrix.drama): Unlock Premium
- DramaWave (com.dramawave.app): Unlock Premium
- Duolingo (com.duolingo): Unlock Premium
- ESET Mobile Security (com.eset.ems2.gp): Enable premium license
- Finch (com.finch.finch): Unlock Plus
- HiTV (com.captha.didymoi): Unlock VIP
- Hongguo (com.phoenix.read): Unlock Premium / VIP
- Huanxiu Sleep (com.huanxiu.HXAweme): Unlock SVIP Features
- InShot (com.camerasideas.instashot): Unlock Premium
- Knowunity (de.knowunity.app): Unlock Premium
- MX Player Pro (com.mxtech.videoplayer.pro): Unlock MX Player Pro
- MagoVideo (mobi.charmer.magovideo): Unlock Premium
- Mangra - Manga Translator (com.basel.mangra): Unlock Premium
- Mouse Jiggler (be.mm.mouse_jiggler): Unlock Premium
- Music Pitcher Radio (com.appums.music_pitcher_radio): Unlock Pro Features
- Music Player (mymusic.offlinemusicplayer.mp3player.playmusic): Unlock Premium Features
- My Diary (mydiary.journal.diary.diarywithlock.diaryjournal.secretdiary): Unlock Premium Features
- My Drama (com.dashdramas): Unlock Premium
- Nova Launcher (com.teslacoilsw.launcher): Unlock Prime
- Photex Companion (pl.mobimax.photex): Unlock Premium (Experimental)
- PhotoApp (com.scaleup.photofx): Unlock Premium 
- Photoshop Express (com.adobe.psmobile): Unlock Photoshop Express Premium
- Polarr (photo.editor.polarr): Unlock Premium (Experimental)
- Pou (me.pou.app): Unlimited Coins; Unlock everything
- ReelShort (com.newleaf.app.android.victor): Unlock Premium Features
- Remini (com.bigwinepot.nwdn.international): Unlock Premium (Experimental)
- Ringtone Maker: Music Cutter (ringtonemaker.musiccutter.customringtones.freeringtonemake): Unlock Premium Features
- Screen Translate (com.spaceship.screen.textcopy): Unlock Premium Features
- SideMe (com.sideme): Unlimited Energy; Unlock Premium
- SofaScore (com.sofascore.results): Unlock Premium & Remove Ads
- Telegram (org.telegram.messenger): Unlock Telegram Premium
- To-Do List (todolist.scheduleplanner.dailyplanner.todo.reminders): Unlock Premium Features
- TrebEdit (com.teejay.trebedit): Unlock Premium Features
- Video Downloader (video.downloader.videodownloader): Unlock Premium
- Video Guru (videoeditor.videomaker.videoeditorforyoutube): Unlock Pro Features
- VivaCut (com.quvideo.vivacut): Unlock Premium
- Voice Changer (voicechanger.voiceeffects.soundeffects.voiceavatar): Unlock Premium Features
- Wearfit Pro (com.wakeup.howear): Unlock VIP
- iDrama (com.gooddrama.idrama): Unlock Premium
- 记账助手 (com.chenupt.money): Unlock Premium Features

## Unverifiable / needs stock APK

- All non-premium apps above except Brave stable 1.102.72 / Vivaldi 8.3.4192.96 / Beeper 4.70.2 (stock APKs on hand, declared versions match): newer-version fingerprint updates cannot be verified without the new stock APK.
- SofaScore Bypass Login Requirements declares a null version; left unchanged (login-bypass, outside this update, needs verified APK).
