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

    /**
     * A run folder saved after a load carries that load's suffix in its stored name; the next load extracts it under
     * its name without suffixes and its own suffix. A folder of two suffixes, as loads made it before, is found too.
     */
    @Test
    public void resolvesTheFolderALoadMadeOfANameSavedAfterAnEarlierLoad() throws Exception {
        File root = Files.createTempDirectory("c3r").toFile();
        File caver3 = mkdir(root, "caver3");
        File stored = new File("/nonexistent/caver3/out_20260101000000_1cqw_20261025171600");

        File twoSuffixes = mkdir(caver3, "out_20260101000000_1cqw_20261025171600_20261026080000");
        assertEquals(twoSuffixes, Caver3OutputDirResolver.resolve(caver3, stored));

        File oneSuffix = mkdir(caver3, "out_20260101000000_1cqw_20261026090000");
        assertEquals(oneSuffix, Caver3OutputDirResolver.resolve(caver3, stored));
    }

    /** Of several folders of the same run, the one whose last suffix is newest wins, not the one last by name. */
    @Test
    public void picksTheNewestLastSuffix() throws Exception {
        File root = Files.createTempDirectory("c3r").toFile();
        File caver3 = mkdir(root, "caver3");
        mkdir(caver3, "out_20260101000000_1cqw_20261026090000_20261025000000");
        File newest = mkdir(caver3, "out_20260101000000_1cqw_20261026080000");
        File stored = new File("/nonexistent/caver3/out_20260101000000_1cqw");

        assertEquals(newest, Caver3OutputDirResolver.resolve(caver3, stored));
    }

    /** Digits that are not a time suffix of 14 belong to the name. */
    @Test
    public void digitsThatAreNotASuffixBelongToTheName() throws Exception {
        File root = Files.createTempDirectory("c3r").toFile();
        File caver3 = mkdir(root, "caver3");
        mkdir(caver3, "out_20260101000000_1cqw_20261026080000");
        File shortDigits = mkdir(caver3, "out_20260101000000_12345_20261026080000");

        assertNull(Caver3OutputDirResolver.resolve(caver3, new File("/nonexistent/caver3/out_20260101000000_1cqw2")));
        assertEquals(shortDigits,
                Caver3OutputDirResolver.resolve(caver3, new File("/nonexistent/caver3/out_20260101000000_12345")));
    }

    /** A stored name that is a step out of the caver3 folder is no run folder. */
    @Test
    public void aStepOutOfTheFolderIsNoRunFolder() throws Exception {
        File root = Files.createTempDirectory("c3r").toFile();
        File caver3 = mkdir(root, "caver3");

        assertNull(Caver3OutputDirResolver.resolve(caver3, new File("/nonexistent/caver3/..")));
        assertNull(Caver3OutputDirResolver.resolve(caver3, new File("/nonexistent/caver3/.")));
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
