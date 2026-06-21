package com.caversoft.tunnel.util;

import java.io.File;
import java.nio.file.Files;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import org.junit.Test;

/**
 * Pins the cross-platform resolution of a tunnel's CAVER3 output directory.
 * Regression guard for clean-machine workspace loads, where the bundled output
 * folder is restored under a timestamped name ({@code <name>_<14-digit-timestamp>})
 * rather than its original name.
 */
public class Caver3OutputDirResolverTest {

    private static File mkdir(File parent, String name) {
        File d = new File(parent, name);
        d.mkdirs();
        return d;
    }

    @Test
    public void returnsStoredDirWhenItExists() throws Exception {
        File root = Files.createTempDirectory("c3r").toFile();
        File caver3 = mkdir(root, "caver3");
        File stored = mkdir(caver3, "out_20260101000000_1cqw");

        assertEquals(stored, Caver3OutputDirResolver.resolve(caver3, stored));
    }

    @Test
    public void fallsBackToOriginalNameUnderLocalCaver3() throws Exception {
        File root = Files.createTempDirectory("c3r").toFile();
        File caver3 = mkdir(root, "caver3");
        File local = mkdir(caver3, "out_20260101000000_1cqw");
        // stored path points elsewhere (another machine) and does not exist
        File stored = new File("/nonexistent/caver3/out_20260101000000_1cqw");

        assertEquals(local, Caver3OutputDirResolver.resolve(caver3, stored));
    }

    @Test
    public void resolvesTimestampedRelocation() throws Exception {
        File root = Files.createTempDirectory("c3r").toFile();
        File caver3 = mkdir(root, "caver3");
        File relocated = mkdir(caver3, "out_20260101000000_1cqw_20260621141608");
        File stored = new File("/nonexistent/caver3/out_20260101000000_1cqw");

        assertEquals(relocated, Caver3OutputDirResolver.resolve(caver3, stored));
    }

    @Test
    public void picksNewestTimestampedRelocation() throws Exception {
        File root = Files.createTempDirectory("c3r").toFile();
        File caver3 = mkdir(root, "caver3");
        mkdir(caver3, "out_20260101000000_1cqw_20260621141002");
        File newer = mkdir(caver3, "out_20260101000000_1cqw_20260621141608");
        File stored = new File("/nonexistent/caver3/out_20260101000000_1cqw");

        assertEquals(newer, Caver3OutputDirResolver.resolve(caver3, stored));
    }

    @Test
    public void returnsNullWhenNothingMatches() throws Exception {
        File root = Files.createTempDirectory("c3r").toFile();
        File caver3 = mkdir(root, "caver3");
        File stored = new File("/nonexistent/caver3/out_20260101000000_1cqw");

        assertNull(Caver3OutputDirResolver.resolve(caver3, stored));
        assertNull("null stored dir yields null", Caver3OutputDirResolver.resolve(caver3, null));
    }
}
