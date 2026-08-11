package cz.caver.nma;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * Tests for {@link MustangWrapper#stageInputs(File, String[])}.
 * <p>
 * THE FIXTURES ARE DELIBERATELY MALFORMED, and that is the whole point. The pinned reference
 * structures (1cqw, 1bn6) are already in normal form, so normalising them in place is
 * byte-idempotent: a test written against those would pass whether or not the staging fix exists,
 * and would prove nothing. Every fixture here is missing its terminal {@code END} record, so
 * normalisation demonstrably changes it — which is what makes "the original is unchanged" a real
 * assertion rather than a tautology.
 */
public class MustangInputStagingTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    /**
     * A full-width 80-column ATOM record. The width matters: {@code fixPdbFileSpacing} reads
     * {@code line.substring(67, 77)} on every ATOM line, so a short fixture would blow up with a
     * StringIndexOutOfBoundsException that the method does not catch, and the failure would look
     * like a defect in the code under test rather than in the fixture.
     */
    private static final String ATOM_LINE =
            "ATOM      1  N   ALA A   1      10.000   0.000   0.000  1.00  0.00           N  ";

    @Test
    public void theFixtureIsTheWidthTheParserAssumes() {
        assertEquals("fixture must be a full-width PDB record", 80, ATOM_LINE.length());
    }

    /** Writes a PDB that is missing its terminal END, so normalisation must change it. */
    private File malformedPdb(File dir, String name, String resName) throws Exception {
        File f = new File(dir, name);
        String body = ATOM_LINE.replace("ALA", resName) + System.lineSeparator();
        Files.write(f.toPath(), body.getBytes(StandardCharsets.UTF_8));
        return f;
    }

    private static String read(File f) throws Exception {
        return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
    }

    // --- the defect this exists to fix ----------------------------------------

    @Test
    public void theUsersOwnFileIsNeverModified() throws Exception {
        File src = tmp.newFolder("src");
        File original = malformedPdb(src, "1abc.pdb", "ALA");
        byte[] before = Files.readAllBytes(original.toPath());

        MustangWrapper.stageInputs(tmp.newFolder("session"), new String[]{original.getAbsolutePath()});

        assertArrayEquals("staging must not touch the user's structure file",
                before, Files.readAllBytes(original.toPath()));
        assertFalse("precondition: the fixture must lack END, or this test proves nothing",
                new String(before, StandardCharsets.UTF_8).contains("END"));
    }

    @Test
    public void writingToTheStagedCopyCannotReachTheOriginal() throws Exception {
        // This is the property that makes it safe to point the normalisers at the staged path:
        // the copy has to be an independent file, not a link or the same inode.
        File original = malformedPdb(tmp.newFolder("src"), "1abc.pdb", "ALA");
        byte[] before = Files.readAllBytes(original.toPath());

        List<String> staged = MustangWrapper.stageInputs(
                tmp.newFolder("session"), new String[]{original.getAbsolutePath()});
        assertEquals(1, staged.size());
        assertNotEquals("copy and original must not be the same path",
                original.getAbsolutePath(), staged.get(0));

        // Stands in for addToPdbFileEndIfNeeded/fixPdbFileSpacing, which cannot be called here:
        // they log through com.caversoft.log.Log, which NPEs without a running platform. What is
        // being pinned is that a write to the copy is invisible to the original.
        File copy = new File(staged.get(0));
        Files.write(copy.toPath(), ("END" + System.lineSeparator()).getBytes(StandardCharsets.UTF_8),
                java.nio.file.StandardOpenOption.APPEND);

        assertTrue("the copy took the write", read(copy).contains("END"));
        assertArrayEquals("the user's structure file must be byte-identical afterwards",
                before, Files.readAllBytes(original.toPath()));
    }

    // --- collision, order, naming ---------------------------------------------

    @Test
    public void sameBasenameFromDifferentDirectoriesDoesNotCollide() throws Exception {
        // Two structures can legitimately be loaded from different directories under the same
        // file name. A flat staging area would let the second overwrite the first, silently
        // turning an alignment of A and B into an alignment of B with itself.
        File a = malformedPdb(tmp.newFolder("dirA"), "same.pdb", "ALA");
        File b = malformedPdb(tmp.newFolder("dirB"), "same.pdb", "GLY");

        List<String> staged = MustangWrapper.stageInputs(tmp.newFolder("session"),
                new String[]{a.getAbsolutePath(), b.getAbsolutePath()});

        assertEquals(2, staged.size());
        assertNotEquals("staged copies must not be the same path", staged.get(0), staged.get(1));
        assertTrue("first copy must retain its own content", read(new File(staged.get(0))).contains("ALA"));
        assertTrue("second copy must retain its own content", read(new File(staged.get(1))).contains("GLY"));
    }

    @Test
    public void basenamesArePreservedExactly() throws Exception {
        // Mustang writes only the BASENAME into .afasta/.rms_rot, and structure matching reads it
        // back. Renaming a staged copy would break that lookup.
        File a = malformedPdb(tmp.newFolder("dirA"), "same.pdb", "ALA");
        File b = malformedPdb(tmp.newFolder("dirB"), "same.pdb", "GLY");

        List<String> staged = MustangWrapper.stageInputs(tmp.newFolder("session"),
                new String[]{a.getAbsolutePath(), b.getAbsolutePath()});

        for (String s : staged) {
            assertEquals("same.pdb", new File(s).getName());
        }
    }

    @Test
    public void callerOrderIsPreserved() throws Exception {
        // -i is variadic and position 1 is the alignment's REFERENCE structure, so a reordering
        // here would silently change which structure everything is aligned against.
        File first = malformedPdb(tmp.newFolder("d0"), "zzz.pdb", "ALA");
        File second = malformedPdb(tmp.newFolder("d1"), "aaa.pdb", "GLY");

        List<String> staged = MustangWrapper.stageInputs(tmp.newFolder("session"),
                new String[]{first.getAbsolutePath(), second.getAbsolutePath()});

        // Deliberately reverse-alphabetical input order: a directory listing would flip these.
        assertEquals("zzz.pdb", new File(staged.get(0)).getName());
        assertEquals("aaa.pdb", new File(staged.get(1)).getName());
        assertTrue(read(new File(staged.get(0))).contains("ALA"));
        assertTrue(read(new File(staged.get(1))).contains("GLY"));
    }

    @Test
    public void stagedCopiesLiveUnderTheSessionDirectory() throws Exception {
        File session = tmp.newFolder("session");
        File original = malformedPdb(tmp.newFolder("src"), "1abc.pdb", "ALA");

        List<String> staged = MustangWrapper.stageInputs(session, new String[]{original.getAbsolutePath()});

        assertTrue("staged copies belong to the run that produced them, not to a global temp dir",
                staged.get(0).startsWith(session.getAbsolutePath()));
    }

    // --- failure behaviour -----------------------------------------------------

    @Test
    public void aNullStagingRootFailsCleanlyRatherThanThrowingNPE() {
        try {
            MustangWrapper.stageInputs(null, new String[]{"whatever.pdb"});
            fail("expected IOException");
        } catch (Exception e) {
            assertTrue("must be an IOException, not an NPE: " + e.getClass().getName(),
                    e instanceof java.io.IOException);
        }
    }

    @Test
    public void anEmptyInputListStagesNothingAndSucceeds() throws Exception {
        List<String> staged = MustangWrapper.stageInputs(tmp.newFolder("session"), new String[0]);
        assertEquals(Arrays.asList(), staged);
    }
}
