// Compile-time stub only; NOT packaged into the extension dex.
// Real class is Brave's ProfileManager; the zahid* methods are injected
// into it at patch time by the Experimental privacy patches.
package org.chromium.chrome.browser.profiles;

public class ProfileManager {
    public static void zahidHardPrivacy(Profile p) {}
    public static void zahidHttpsFirst(Profile p) {}
    public static void zahidWebRtcPublic(Profile p) {}
    public static void zahidWebRtcStrict(Profile p) {}
    public static void zahidSpeedDefaults(Profile p) {}
    public static void zahidNoTranslateAutofill(Profile p) {}
    public static void zahidBackgroundPlay(Profile p) {}
    public static void zahidSocialEmbeds(Profile p) {}
}
