package supersonic.d3d12;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Entry point of the D3D12 backend. Every generated shim class calls init() once.
 * Current state: pass-through (calls reach LWJGL unchanged). The native D3D12 renderer plugs in here.
 */
public final class D3D12Backend {
    public static final String VERSION = "1.0.0";
    private static final AtomicBoolean STARTED = new AtomicBoolean();
    private static volatile boolean nativeLoaded;

    private D3D12Backend() {}

    public static void init() {
        if (!STARTED.compareAndSet(false, true)) return;
        try {
            System.loadLibrary("supersonic_d3d12");
            nativeLoaded = true;
        } catch (UnsatisfiedLinkError e) {
            nativeLoaded = false; // no native renderer yet: calls stay pass-through
        }
        System.out.println("[Supersonic D3D12] shim " + VERSION + " active, mode="
                + (nativeLoaded ? "native" : "pass-through"));
    }

    public static boolean isNative() {
        return nativeLoaded;
    }
}
