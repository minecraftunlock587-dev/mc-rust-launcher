package net.kdt.pojavlaunch.utils;

public class JREUtils {
    static {
        System.loadLibrary("pojavexec");
    }

    public static native void setupBridgeWindow(Object surface);
    public static native void releaseBridgeWindow();
}
