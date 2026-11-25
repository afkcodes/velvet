package codes.afk.velvet.dovi;

/**
 * Velvet's binding to libvelvet_dovi.so, its bridge to libdovi (dovi_tool's {@code dolby_vision} crate), built by
 * {@code third_party/libdovi/build.sh}.
 *
 * <p>The library is loaded the first time this class is used, on that thread. Ask {@link #available()} first: where the
 * library did not load (an ABI it isn't built for, such as an x86 emulator or the JVM running unit tests), the other
 * methods throw {@link UnsatisfiedLinkError}. The native methods never throw otherwise; a failure returns null.
 */
public final class LibDovi {
    private static final boolean AVAILABLE = load();

    private LibDovi() {}

    /** Whether the library is loaded and its methods bound. */
    public static boolean available() {
        return AVAILABLE;
    }

    /**
     * Converts the HEVC UNSPEC62 NAL unit at {@code nal[offset, offset + length)}, from its two-byte header on and
     * with its emulation prevention bytes as it stands in a frame, holding a Dolby Vision profile 7 (or 8) RPU, into
     * the same NAL unit with the RPU as profile 8.1 (dovi_tool's mode 2).
     *
     * @return the new NAL unit, from its header on; null when the bytes are not a valid profile 7 or 8 RPU, the range
     *     is outside the array, or anything else fails.
     */
    public static native byte[] convertRpu(byte[] nal, int offset, int length);

    /** The version of the {@code dolby_vision} crate the library is built with, such as "3.4.0"; null on failure. */
    public static native String version();

    private static native boolean isLoaded();

    private static boolean load() {
        try {
            System.loadLibrary("velvet_dovi");
            return isLoaded();
        } catch (UnsatisfiedLinkError e) {
            return false;
        }
    }
}
