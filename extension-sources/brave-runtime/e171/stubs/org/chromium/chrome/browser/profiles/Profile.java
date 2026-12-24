// Compile-time stub only; NOT packaged into the extension dex.
// Real class is Brave's org.chromium.chrome.browser.profiles.Profile.
// 1.0.31: obfuscated accessors verified in stock BraveMonoarm64
// 1.102.72 classes2.dex (bundle pinned to that exact build; same
// verification as Experimental 1 1.0.24):
//   h()Z = isOffTheRecord (mOtrProfileId != null)
//   g()Z = native profile pointer != 0 (false after onNativeDestroyed)
package org.chromium.chrome.browser.profiles;

public class Profile {
    public boolean h() { return false; }
    public boolean g() { return false; }
}
