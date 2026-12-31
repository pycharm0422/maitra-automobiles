package in.maitraautomobiles.store.vehicle;

import in.maitraautomobiles.store.common.ApiException;

/** Reads a photo's type from its own first bytes, not from the type or name the browser sent. */
final class ImageType {
    private ImageType() {}

    /** Gives the type of a photo. Throws when the file is not a JPG, PNG or WebP photo. Calls startsWith. */
    static String of(byte[] d) {
        if (d.length > 12) {
            if (startsWith(d, 0, 0xFF, 0xD8, 0xFF)) {
                return "image/jpeg";
            }
            if (startsWith(d, 0, 0x89, 'P', 'N', 'G')) {
                return "image/png";
            }
            if (startsWith(d, 0, 'R', 'I', 'F', 'F') && startsWith(d, 8, 'W', 'E', 'B', 'P')) {
                return "image/webp";
            }
        }
        throw ApiException.badRequest("Upload a JPG, PNG or WebP photo.");
    }

    /** Compares some bytes of the file with the ones that a type begins with. */
    private static boolean startsWith(byte[] d, int from, int... expected) {
        for (int i = 0; i < expected.length; i++) {
            if ((d[from + i] & 0xFF) != expected[i]) {
                return false;
            }
        }
        return true;
    }
}
