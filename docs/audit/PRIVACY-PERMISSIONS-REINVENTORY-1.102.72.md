# Brave Privacy Permissions re-inventory — 1.102.72 Monoarm64 (2026-12-25)

Method: permission strings extracted from the binary AndroidManifest.xml string pool of the exact stock `BraveMonoarm64-1.102.72.apk` used for patch-time tests, compared with the 1.101.63 triage table in `BravePrivacyPermissionsPatch.kt` (54 unique). This is a manifest inventory, not a runtime proof.

## Still present and already owned by the patch (defaults unchanged)
ACCESS_ADSERVICES_ATTRIBUTION, POST_PROMOTED_NOTIFICATIONS, HAND_TRACKING, SCENE_UNDERSTANDING_FINE, com.chrome.permission.DEVICE_EXTRAS (recommended-strip, default true); ACCESS_COARSE/FINE_LOCATION, BLUETOOTH*, CAMERA, RECORD_AUDIO, USE_BIOMETRIC, USE_FINGERPRINT, QUERY_ALL_PACKAGES, READ/WRITE_EXTERNAL_STORAGE, REQUEST_INSTALL_PACKAGES, ACCESS_HID, CAPTURE_KEYBOARD (optional, default false). Kept as before: VIBRATE, WAKE_LOCK, DOWNLOAD_WITHOUT_NOTIFICATION, RUN_USER_INITIATED_JOBS, INTERNET, ACCESS_NETWORK_STATE, ACCESS_WIFI_STATE, FOREGROUND_SERVICE*.

## Present in 1.102.72, not in the 1.101.63 table — classification, no code change made
- Keep (core/feature): ACCESS_LOCAL_NETWORK, BIND_AUTOFILL_SERVICE, BIND_JOB_SERVICE, BIND_REMOTEVIEWS, BIND_VPN_SERVICE, CREDENTIAL_MANAGER_SET_ORIGIN / QUERY_CANDIDATE_CREDENTIALS / SET_ALLOWED_PROVIDERS (passkeys), GLOBAL_SEARCH, MODIFY_AUDIO_SETTINGS, POST_NOTIFICATIONS, QUERY_ADVANCED_PROTECTION_MODE, REORDER_TASKS, REPOSITION_SELF_WINDOWS, USE_LOOPBACK_INTERFACE, USE_PINNED_WINDOWING_LAYER, com.brave.browser.permission.* (C2D_MESSAGE, CHILD_SERVICE, DEBUG, READ_WRITE_BOOKMARK_FOLDERS), com.google.android.c2dm.permission.RECEIVE/SEND (push), com.google.android.gms.permission.INTERNAL_BROADCAST, com.android.launcher.permission.INSTALL_SHORTCUT.
- Note: BIND_VPN_SERVICE remains in the stock manifest even though the Origin VPN switch/library are removed by patch; stripping it is a separate decision for Zahid, not done here.
- No new advertising/attribution permission beyond ACCESS_ADSERVICES_ATTRIBUTION was found; no AD_ID / TOPICS / CUSTOM_AUDIENCE entries in this manifest.

Conclusion: no missing recommended-strip permission found in 1.102.72; defaults stand. Any new strip category needs Zahid's decision first.
