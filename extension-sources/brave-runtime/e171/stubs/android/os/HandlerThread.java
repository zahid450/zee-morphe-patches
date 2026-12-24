// Compile-time stub only; NOT packaged. Real class is android.os.HandlerThread.
package android.os;
public class HandlerThread extends Thread {
    public HandlerThread(String name) { super(name); }
    public Looper getLooper() { return null; }
    public boolean quitSafely() { return true; }
}
