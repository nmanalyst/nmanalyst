package com.caversoft.tunnel.util;

import java.io.File;
import java.nio.file.Files;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import org.junit.Test;

/**
 * Pins the folder a workspace load reads a CAVER run from: this load's own copy, {@code <caver3>/<name>_<suffix>},
 * the run folder's name without the time suffixes of earlier loads, whatever path the workspace recorded and whether
 * or not that path exists.
 */
public class Caver3OutputDirResolverTest {

    private static final String LOAD = "20261105120000";

    private static File mkdir(File parent, String name) {
        File d = new File(parent, name);
        d.mkdirs();
        return d;
    }

    /** The recorded folder exists in the caver3 folder, as on the machine that computed the run: the copy is named. */
    @Test
    public void namesThisLoadsCopyEvenWhenTheRecordedFolderExists() throws Exception {
        File caver3 = mkdir(Files.createTempDirectory("c3r").toFile(), "caver3");
        File recorded = mkdir(caver3, "out_20260101000000_1cqw");

        assertEquals(new File(caver3, "out_20260101000000_1cqw_" + LOAD),
                Caver3OutputDirResolver.loadCopy(caver3, recorded, LOAD));
    }

    /** A path from another machine gives its folder name under this machine's caver3 folder. */
    @Test
    public void takesTheFolderNameOfAPathFromAnotherMachine() throws Exception {
        File caver3 = mkdir(Files.createTempDirectory("c3r").toFile(), "caver3");
        File expected = new File(caver3, "out_20260101000000_1cqw_" + LOAD);

        assertEquals(expected, Caver3OutputDirResolver.loadCopy(caver3,
                new File("/nonexistent/caver3/out_20260101000000_1cqw"), LOAD));
        assertEquals(expected, Caver3OutputDirResolver.loadCopy(caver3,
                new File("C:\\Users\\someone\\nmanalyst\\caver3\\out_20260101000000_1cqw"), LOAD));
    }

    /**
     * A run folder saved after a load carries that load's suffix in its stored name, and folders of two suffixes were
     * made by loads before: the copy has the name without them and this load's suffix only.
     */
    @Test
    public void dropsTheSuffixesOfEarlierLoads() throws Exception {
        File caver3 = mkdir(Files.createTempDirectory("c3r").toFile(), "caver3");
        File expected = new File(caver3, "out_20260101000000_1cqw_" + LOAD);

        assertEquals(expected, Caver3OutputDirResolver.loadCopy(caver3,
                new File("/nonexistent/caver3/out_20260101000000_1cqw_20261025171600"), LOAD));
        assertEquals(expected, Caver3OutputDirResolver.loadCopy(caver3,
                new File("/nonexistent/caver3/out_20260101000000_1cqw_20261025171600_20261026080000"), LOAD));
    }

    /** Digits that are not a time suffix of 14 belong to the name. */
    @Test
    public void digitsThatAreNotASuffixBelongToTheName() throws Exception {
        File caver3 = mkdir(Files.createTempDirectory("c3r").toFile(), "caver3");

        assertEquals(new File(caver3, "out_20260101000000_12345_" + LOAD), Caver3OutputDirResolver.loadCopy(caver3,
                new File("/nonexistent/caver3/out_20260101000000_12345"), LOAD));
    }

    /** No copy is named for a step out of the folder, a missing recorded path, or a load without a suffix. */
    @Test
    public void namesNoCopyWithoutARunFolderNameOrALoad() throws Exception {
        File caver3 = mkdir(Files.createTempDirectory("c3r").toFile(), "caver3");

        assertNull(Caver3OutputDirResolver.loadCopy(caver3, new File("/nonexistent/caver3/.."), LOAD));
        assertNull(Caver3OutputDirResolver.loadCopy(caver3, new File("/nonexistent/caver3/."), LOAD));
        assertNull("null stored dir yields null", Caver3OutputDirResolver.loadCopy(caver3, null, LOAD));
        assertNull("no load suffix yields null", Caver3OutputDirResolver.loadCopy(caver3,
                new File("/nonexistent/caver3/out_20260101000000_1cqw"), null));
        assertNull("no caver3 folder yields null", Caver3OutputDirResolver.loadCopy(null,
                new File("/nonexistent/caver3/out_20260101000000_1cqw"), LOAD));
    }
}
