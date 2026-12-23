package dev.quant.os;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.tukaani.xz.LZMA2Options;
import org.tukaani.xz.XZOutputStream;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Random;

public class EngineFilesTest {
    private static final long PLENTY = 1L << 40;
    @Rule public final TemporaryFolder tmp = new TemporaryFolder();
    private final byte[] body = new byte[300_000];
    private File dir;

    @Before
    public void setUp() {
        new Random(1).nextBytes(body);
        dir = new File(tmp.getRoot(), "engine/new");
    }

    private byte[] pack(String name, boolean wrongHash) throws Exception {
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        try (DataOutputStream d = new DataOutputStream(new XZOutputStream(raw, new LZMA2Options(1)))) {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(body);
            if (wrongHash) hash[0]++;
            d.writeInt(1);
            d.writeUTF(name);
            d.writeLong(body.length);
            d.write(hash);
            d.write(body);
        }
        return raw.toByteArray();
    }

    private void unpack(byte[] xz, long free) throws IOException {
        EngineFiles.unpack(new ByteArrayInputStream(xz), dir, free, percent -> { });
    }

    private void refused(byte[] xz, long free) {
        try {
            unpack(xz, free);
            fail("should have been refused");
        } catch (IOException expected) {
            assertFalse(new File(dir, ".ready").exists());
        }
    }

    @Test
    public void unpacksReadOnlyAndMarksReady() throws Exception {
        unpack(pack("libxul.so", false), PLENTY);
        File lib = new File(dir, "libxul.so");
        assertArrayEquals(body, Files.readAllBytes(lib.toPath()));
        assertFalse(Files.getPosixFilePermissions(lib.toPath()).toString().contains("WRITE"));
        assertTrue(new File(dir, ".ready").isFile());
    }

    @Test
    public void damagedFileNeverGetsItsRealName() throws Exception {
        refused(pack("libxul.so", true), PLENTY);
        assertFalse(new File(dir, "libxul.so").exists());
    }

    @Test
    public void cutOffFileIsRefusedAndTheNextRunRecovers() throws Exception {
        byte[] whole = pack("libxul.so", false);
        refused(Arrays.copyOf(whole, whole.length / 2), PLENTY);
        unpack(whole, PLENTY);
        assertTrue(new File(dir, ".ready").isFile());
        assertFalse(new File(dir, "libxul.so.part").exists());
    }

    @Test
    public void refusesWithoutEnoughSpace() throws Exception {
        refused(pack("libxul.so", false), EngineFiles.NEEDED - 1);
    }

    @Test
    public void refusesNamesThatLeaveTheFolder() throws Exception {
        refused(pack("../libxul.so", false), PLENTY);
        assertFalse(new File(dir.getParentFile(), "libxul.so").exists());
    }

    @Test
    public void removesOlderEngines() throws Exception {
        File old = new File(dir.getParentFile(), "old");
        assertTrue(old.mkdirs());
        Files.write(new File(old, "libxul.so").toPath(), body);
        unpack(pack("libxul.so", false), PLENTY);
        assertFalse(old.exists());
    }
}
