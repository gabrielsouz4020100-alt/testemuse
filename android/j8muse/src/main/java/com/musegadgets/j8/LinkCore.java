package com.musegadgets.j8;

/** The SDK calls back synchronously. Own this object on one handler thread. */
final class LinkCore {
    static { System.loadLibrary("muse_j8"); }

    interface Platform {
        int notifyPairing(byte[] data);
        void disconnectPairing();
        byte[] randomBytes(int size);
        boolean savePairing(byte[] access, byte[] refresh, byte[] proofKey);
        boolean erasePairing();
        boolean hasPairing();
        void pairingEvent(int event);
    }

    static native long create(Platform platform, byte[] identity, byte[] token);
    static native void destroy(long handle);
    static native void connected(long handle, long elapsedMs);
    static native void disconnected(long handle);
    static native void mtu(long handle, int mtu);
    static native void receive(long handle, byte[] data);
    static native void poll(long handle, long elapsedMs);
    static native boolean confirm(long handle);
    static native byte[] status(long handle);

    private LinkCore() {}
}
