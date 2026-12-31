package org.lwjgl.glfw;

public class CallbackBridge {
    public static int windowWidth = 1280;
    public static int windowHeight = 720;
    public static int physicalWidth = 1280;
    public static int physicalHeight = 720;
    public static volatile boolean isGrabbing = false;

    static {
        System.loadLibrary("pojavexec");
    }

    public static native boolean nativeAttachThreadToOther(boolean isAndroid, boolean isUseStackQueueBool);
    public static native void nativeSetWindowAttrib(int attrib, int value);
    public static native void nativeSetUseInputStackQueue(boolean useInputStackQueue);
    public static native boolean nativeSendChar(char codepoint);
    public static native boolean nativeSendCharMods(char codepoint, int mods);
    public static native void nativeSendKey(int key, int scancode, int action, int mods);
    public static native void nativeSendCursorPos(float x, float y);
    public static native void nativeSendMouseButton(int button, int action, int mods);
    public static native void nativeSendScroll(double xoffset, double yoffset);
    public static native void nativeSendScreenSize(int width, int height);

    public static String accessAndroidClipboard(int type, String copy) {
        return "";
    }

    public static void onGrabStateChanged(boolean grabbing) {
        isGrabbing = grabbing;
    }

    public static void onDirectInputEnable() {}
}
