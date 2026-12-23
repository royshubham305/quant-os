package javax.microedition.media;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

public final class Manager {
    public static final String TONE_DEVICE_LOCATOR = "device://tone";

    private Manager() {
    }

    public static Player createPlayer(InputStream in, String type) throws IOException, MediaException {
        if (in == null) throw new IllegalArgumentException();
        ByteArrayOutputStream all = new ByteArrayOutputStream(4096);
        byte[] b = new byte[4096];
        for (int n; (n = in.read(b)) > 0; ) all.write(b, 0, n);
        return new Sound(all.toByteArray(), type);
    }

    public static Player createPlayer(String where) throws IOException, MediaException {
        if (where == null) throw new IllegalArgumentException();
        if (where.equals(TONE_DEVICE_LOCATOR)) return new Sound(null, "audio/x-tone-seq");
        throw new MediaException("cannot play " + where);
    }

    public static native void playTone(int note, int ms, int volume) throws MediaException;

    public static String[] getSupportedContentTypes(String protocol) {
        return new String[] {"audio/midi", "audio/x-wav", "audio/mpeg", "audio/x-tone-seq"};
    }

    public static String[] getSupportedProtocols(String type) {
        return new String[] {"device"};
    }
}
