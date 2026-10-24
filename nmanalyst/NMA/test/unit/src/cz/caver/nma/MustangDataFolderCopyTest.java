package cz.caver.nma;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Arrays;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * Unit tests for {@link MustangDataFolderCopy}: where the macOS copy of Mustang lives, when it is reused, when it is
 * made again, and the installed binary as the fallback. Plain files stand for the binary: the class copies bytes and
 * never runs them.
 */
public class MustangDataFolderCopyTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private File installed;
    private File dataFolder;

    @Before
    public void anInstalledBinaryAndAnEmptyDataFolder() throws Exception {
        File lib = tmp.newFolder("installation", "lib", "mustang");
        installed = new File(lib, "mustang-3.2.4");
        Files.write(installed.toPath(), "the bundled binary's bytes".getBytes(StandardCharsets.UTF_8));
        dataFolder = tmp.newFolder("nmanalyst");
    }

    @Test
    public void theCopyLivesInAFolderNamedByTheBinarysChecksum() {
        String sha256 = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
        assertEquals(new File(new File(new File(dataFolder, "mustang"), "0123456789abcdef"), "mustang-3.2.4"),
                MustangDataFolderCopy.copyLocation(dataFolder, sha256, "mustang-3.2.4"));
    }

    @Test
    public void aMissingCopyIsMadeExecutableWithTheInstalledBytes() throws Exception {
        MustangDataFolderCopy.Result r = MustangDataFolderCopy.prepare(installed, dataFolder);

        assertEquals(MustangDataFolderCopy.Outcome.MADE, r.getOutcome());
        assertEquals(MustangDataFolderCopy.copyLocation(dataFolder, MustangDataFolderCopy.sha256(installed),
                "mustang-3.2.4"), r.getBinary());
        assertArrayEquals(Files.readAllBytes(installed.toPath()), Files.readAllBytes(r.getBinary().toPath()));
        assertTrue("the copy is not executable", r.getBinary().canExecute());
        assertEquals("only the copy is left in its folder", Arrays.asList("mustang-3.2.4"),
                Arrays.asList(r.getBinary().getParentFile().list()));
    }

    @Test
    public void aCopyWithTheSameChecksumIsReusedNotWrittenAgain() throws Exception {
        File copy = MustangDataFolderCopy.prepare(installed, dataFolder).getBinary();
        assertTrue(copy.setLastModified(1_000_000_000_000L));
        Object key = Files.readAttributes(copy.toPath(), BasicFileAttributes.class).fileKey();

        MustangDataFolderCopy.Result r = MustangDataFolderCopy.prepare(installed, dataFolder);

        assertEquals(MustangDataFolderCopy.Outcome.REUSED, r.getOutcome());
        assertEquals(copy, r.getBinary());
        assertEquals("the copy was written again", 1_000_000_000_000L, copy.lastModified());
        assertEquals("the copy was replaced", key, Files.readAttributes(copy.toPath(), BasicFileAttributes.class).fileKey());
    }

    @Test
    public void aCopyThatDiffersFromTheInstalledBinaryIsMadeAgain() throws Exception {
        File copy = MustangDataFolderCopy.copyLocation(dataFolder, MustangDataFolderCopy.sha256(installed), "mustang-3.2.4");
        assertTrue(copy.getParentFile().mkdirs());
        Files.write(copy.toPath(), "a truncated or altered copy".getBytes(StandardCharsets.UTF_8));

        MustangDataFolderCopy.Result r = MustangDataFolderCopy.prepare(installed, dataFolder);

        assertEquals(MustangDataFolderCopy.Outcome.MADE, r.getOutcome());
        assertEquals(copy, r.getBinary());
        assertArrayEquals(Files.readAllBytes(installed.toPath()), Files.readAllBytes(copy.toPath()));
        assertTrue("the copy is not executable", copy.canExecute());
    }

    @Test
    public void anotherBinaryGetsItsOwnFolder() throws Exception {
        File first = MustangDataFolderCopy.prepare(installed, dataFolder).getBinary();
        Files.write(installed.toPath(), "the next Mustang's bytes".getBytes(StandardCharsets.UTF_8));

        MustangDataFolderCopy.Result r = MustangDataFolderCopy.prepare(installed, dataFolder);

        assertEquals(MustangDataFolderCopy.Outcome.MADE, r.getOutcome());
        assertNotEquals(first.getParentFile(), r.getBinary().getParentFile());
        assertTrue("the first copy is gone", first.isFile());
    }

    @Test
    public void whenNoCopyCanBeMadeTheInstalledBinaryRuns() throws Exception {
        File notAFolder = tmp.newFile("a-file-where-the-data-folder-should-be");

        MustangDataFolderCopy.Result r = MustangDataFolderCopy.prepare(installed, notAFolder);

        assertEquals(MustangDataFolderCopy.Outcome.FALLBACK, r.getOutcome());
        assertEquals(installed, r.getBinary());
        assertNotNull("no reason given", r.getReason());
        assertFalse(r.getReason().trim().isEmpty());
    }

    @Test
    public void withNoDataFolderTheInstalledBinaryRuns() {
        MustangDataFolderCopy.Result r = MustangDataFolderCopy.prepare(installed, null);

        assertEquals(MustangDataFolderCopy.Outcome.FALLBACK, r.getOutcome());
        assertEquals(installed, r.getBinary());
        assertNotNull(r.getReason());
    }

    @Test
    public void onlyMacOsRunsTheCopy() {
        assertTrue(MustangDataFolderCopy.usesCopy(MustangWrapper.mustangAnchor("mac os x", "aarch64")));
        assertTrue(MustangDataFolderCopy.usesCopy(MustangWrapper.mustangAnchor("Mac OS X", "x86_64")));
        // Windows: the binary loads its cygwin DLLs from its own folder, so it runs where it is installed.
        assertFalse(MustangDataFolderCopy.usesCopy(MustangWrapper.mustangAnchor("windows 10", "amd64")));
        // Linux: no quarantine; the bit ships with the binary.
        assertFalse(MustangDataFolderCopy.usesCopy(MustangWrapper.mustangAnchor("linux", "amd64")));
        assertFalse(MustangDataFolderCopy.usesCopy(MustangWrapper.mustangAnchor("linux", "aarch64")));
        assertFalse(MustangDataFolderCopy.usesCopy(null));
    }
}
