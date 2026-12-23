package dev.quant.os;

import android.content.Context;

import org.tukaani.xz.XZInputStream;

import java.io.DataInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.Arrays;

/**
 * The engine's libraries travel in one xz file, because Android's own APK
 * compression is much weaker. They are unpacked once per engine version.
 */
final class EngineFiles {
    interface Progress {
        void at(int percent);
    }

    static final long NEEDED = 200L << 20;
    private static final String READY = ".ready";
    private static final Object LOCK = new Object();

    private EngineFiles() {
    }

    /** Also used by EngineLoader, before there is a Context. */
    static File folder(String dataDir) {
        return new File(new File(new File(dataDir, "no_backup"), "engine"), BuildConfig.ENGINE_ID);
    }

    /** Call off the UI thread. Returns true when it had to unpack. */
    static boolean prepare(Context c, Progress progress) throws IOException {
        if (!BuildConfig.PACKED) return false;
        File dir = folder(c.getApplicationInfo().dataDir);
        synchronized (LOCK) {
            if (new File(dir, READY).isFile()) return false;
            try (InputStream in = c.getAssets().open("engine.xz")) {
                unpack(in, dir, dir.getParentFile().getUsableSpace(), progress);
            }
            return true;
        }
    }

    /**
     * Each file appears under its real name only after its hash matched, and
     * the folder counts only once the marker exists. An interrupted run has no
     * marker, so the next one starts over.
     */
    static void unpack(InputStream xz, File dir, long free, Progress progress) throws IOException {
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("cannot create " + dir);
        /* Whatever an interrupted run or an older engine left also takes space. */
        for (File old : list(dir.getParentFile())) if (!old.equals(dir)) delete(old);
        for (File part : list(dir)) delete(part);
        if (free < NEEDED) {
            throw new IOException("not enough free space: the engine needs "
                    + (NEEDED >> 20) + " MB, " + (free >> 20) + " MB free");
        }
        byte[] buffer = new byte[1 << 16];
        long done = 0;
        int told = -1;
        try (DataInputStream in = new DataInputStream(new XZInputStream(xz))) {
            int count = in.readInt();
            for (int i = 0; i < count; i++) {
                String name = in.readUTF();
                if (!name.matches("lib[A-Za-z0-9_-]+\\.so")) throw new IOException("bad name " + name);
                long size = in.readLong();
                byte[] want = new byte[32];
                in.readFully(want);
                MessageDigest hash = sha256();
                File part = new File(dir, name + ".part");
                try (FileOutputStream out = new FileOutputStream(part)) {
                    for (long left = size; left > 0; ) {
                        int n = (int) Math.min(buffer.length, left);
                        in.readFully(buffer, 0, n);
                        hash.update(buffer, 0, n);
                        out.write(buffer, 0, n);
                        left -= n;
                        done += n;
                        int percent = (int) Math.min(99, done * 100 / NEEDED);
                        if (percent / 10 != told / 10 || told < 0) progress.at(told = percent);
                    }
                    out.getFD().sync();
                }
                if (!Arrays.equals(want, hash.digest())) throw new IOException("damaged " + name);
                if (!part.setReadOnly() || !part.renameTo(new File(dir, name))) {
                    throw new IOException("cannot finish " + name);
                }
            }
            /* Reading to the end makes xz check its own checksum too. */
            if (in.read() != -1) throw new IOException("unexpected data after the engine");
        }
        try (FileOutputStream out = new FileOutputStream(new File(dir, READY))) {
            out.getFD().sync();
        }
        progress.at(100);
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static File[] list(File dir) {
        File[] all = dir == null ? null : dir.listFiles();
        return all == null ? new File[0] : all;
    }

    private static void delete(File f) {
        for (File child : list(f)) delete(child);
        f.delete();
    }
}
