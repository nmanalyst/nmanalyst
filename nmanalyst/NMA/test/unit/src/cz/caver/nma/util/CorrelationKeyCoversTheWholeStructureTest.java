package cz.caver.nma.util;

import com.caversoft.structure.Structure;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

/**
 * The correlation cache's key covers the whole structure its file holds, never a part of the file (round BZ apply
 * 40b): two different structures loaded under one name get two keys, so the correlation file cached for one is never
 * shown for the other, and one structure loaded from two copies of its file gets one key.
 *
 * <p>Real files: two of the 300 models of the 4TPO loop ensemble, 4tpo.BL00010001.pdb and 4tpo.BL00020001.pdb, read
 * from the ensemble's folder under user.home (each JVM of the round's runs has a fake home with the two files linked
 * into it; without them the tests are skipped, saying so). MODELLER's header (three lines whose scores differ from
 * model to model) is the only difference in their first hundred kilobytes: the atoms, in the same order, have the same
 * coordinates up to Tyr175. A file of a model without that header, as a tool that keeps the coordinates writes it,
 * therefore starts with the same 8 kilobytes as the other model's, which is all the previous key read.</p>
 */
public class CorrelationKeyCoversTheWholeStructureTest {

    private static final String ENSEMBLE = "nma-txte-validation/loop/models/ensemble_300";
    private static final String FIRST = "4tpo.BL00010001.pdb";
    private static final String SECOND = "4tpo.BL00020001.pdb";
    /** The file name both workspaces give their structure, as in check 42's case of two files of one name. */
    private static final String FILE_NAME = "output(1)_4tpo-2-2.pdb";
    private static final List<String> CHAINS = Collections.singletonList("A");
    /** The number of bytes the previous key read. */
    private static final int PREVIOUS_KEY_BYTES = 8192;

    private File home;

    @Before
    public void theModelsAndAHomeOfTheTestsOwn() throws Exception {
        File ensemble = new File(System.getProperty("user.home"), ENSEMBLE);
        Assume.assumeTrue("the loop models are not on this machine (" + ensemble + "): the key was not checked on them",
                new File(ensemble, FIRST).isFile() && new File(ensemble, SECOND).isFile());
        home = Files.createTempDirectory(new File(System.getProperty("user.home")).toPath(), "correlation-whole-key").toFile();
    }

    @Test
    public void twoLoopModelsLoadedUnderOneNameGetTwoKeys() throws Exception {
        String name = "outpwholekey1";
        File first = withoutHeader(model(FIRST), "colleague/" + FILE_NAME);
        File second = withoutHeader(model(SECOND), "reviewer/" + FILE_NAME);
        assertArrayEquals("the case needs two files that start alike",
                Arrays.copyOf(Files.readAllBytes(first.toPath()), PREVIOUS_KEY_BYTES),
                Arrays.copyOf(Files.readAllBytes(second.toPath()), PREVIOUS_KEY_BYTES));
        assertFalse("the case needs two files that differ",
                Arrays.equals(Files.readAllBytes(first.toPath()), Files.readAllBytes(second.toPath())));

        assertNotEquals("two models of the loop, loaded under one name, got one correlation key",
                CorrelationPathCache.generateCacheKey(first, name, CHAINS),
                CorrelationPathCache.generateCacheKey(second, name, CHAINS));

        File firstsCorrelations = file("nmanalyst/caver3/" + name + "_1/" + name + "_corr.dat", "correlations of the first model\n");
        CorrelationPathCache.cachePath(structure(name, first), firstsCorrelations.getAbsolutePath(), CHAINS);
        assertEquals("the first model does not find its own correlation file",
                firstsCorrelations.getAbsolutePath(), CorrelationPathCache.getCachedPath(structure(name, first), CHAINS));
        assertNull("the second model was given the first model's correlation file",
                CorrelationPathCache.getCachedPath(structure(name, second), CHAINS));
    }

    @Test
    public void oneModelFromTwoCopiesOfItsFileGetsOneKey() throws Exception {
        String name = "outpwholekey2";
        File copy = copy(model(FIRST), "colleague/" + FILE_NAME);
        File otherCopy = copy(model(FIRST), "reviewer/" + FILE_NAME);

        assertEquals("one model loaded from two copies of its file got two correlation keys",
                CorrelationPathCache.generateCacheKey(copy, name, CHAINS),
                CorrelationPathCache.generateCacheKey(otherCopy, name, CHAINS));

        File correlations = file("nmanalyst/caver3/" + name + "_1/" + name + "_corr.dat", "correlations of the model\n");
        CorrelationPathCache.cachePath(structure(name, copy), correlations.getAbsolutePath(), CHAINS);
        assertEquals("the model loaded from the other copy does not find the correlation file cached for it",
                correlations.getAbsolutePath(), CorrelationPathCache.getCachedPath(structure(name, otherCopy), CHAINS));

        File noHeader = withoutHeader(model(FIRST), "plain/" + FILE_NAME);
        assertEquals("the same model with and without MODELLER's header (scores only) got two correlation keys",
                CorrelationPathCache.generateCacheKey(copy, name, CHAINS),
                CorrelationPathCache.generateCacheKey(noHeader, name, CHAINS));
    }

    private static File model(String fileName) {
        return new File(new File(System.getProperty("user.home"), ENSEMBLE), fileName);
    }

    /** The model's file from its first atom record on, into a file of the home. */
    private File withoutHeader(File model, String relative) throws Exception {
        String text = new String(Files.readAllBytes(model.toPath()), StandardCharsets.US_ASCII);
        int start = text.startsWith("ATOM") || text.startsWith("HETATM") ? 0 : -1;
        for (String record : new String[]{"\nATOM", "\nHETATM"}) {
            int at = text.indexOf(record);
            if (at >= 0 && (start < 0 || at + 1 < start)) {
                start = at + 1;
            }
        }
        assertTrue("no atom record in " + model, start >= 0);
        return file(relative, text.substring(start));
    }

    private File copy(File model, String relative) throws Exception {
        File f = new File(home, relative);
        assertTrue(f.getParentFile().isDirectory() || f.getParentFile().mkdirs());
        Files.copy(model.toPath(), f.toPath());
        return f;
    }

    private File file(String relative, String text) throws Exception {
        File f = new File(home, relative);
        assertTrue(f.getParentFile().isDirectory() || f.getParentFile().mkdirs());
        Files.write(f.toPath(), text.getBytes(StandardCharsets.US_ASCII));
        return f;
    }

    private static Structure structure(String name, File file) {
        Structure s = new Structure();
        s.setName(name);
        s.setSources(Arrays.asList(file));
        return s;
    }
}
