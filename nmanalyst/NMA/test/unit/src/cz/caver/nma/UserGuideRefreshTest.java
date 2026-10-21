package cz.caver.nma;

import com.caversoft.core.gui.documentation.UserGuideAction;
import com.caversoft.core.utilities.resources.ResourceUtils;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * The user guide that Help · User Guide opens is the copy the core Installer writes into
 * {@code {$CAVER_HOME}/user_guide}. These tests pin two things: the bundled guide is the NMAnalyst
 * one, and the installed copy follows the bundled one when it changes.
 * <p>
 * The second point is the defect this exists for. The Installer used to write the guide only when the
 * copy was missing or empty, so an installation that already held the inherited CAVER Analyst guide
 * kept it for good, whatever a later release bundled.
 */
public class UserGuideRefreshTest {

    /** A small resource of the core module, standing in for the guide in the copy mechanics tests. */
    private static final String SMALL_RESOURCE = "/resources/files/licence_agreement.html";
    private static final String GUIDE_RESOURCE = "/resources/files/" + UserGuideAction.USER_GUIDE_PDF_RESOURCE;

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private static byte[] resource(String name) throws Exception {
        try (InputStream is = ResourceUtils.class.getResourceAsStream(name)) {
            assertNotNull("the core module bundles " + name, is);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = is.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
            return out.toByteArray();
        }
    }

    // --- the bundled guide ------------------------------------------------------

    @Test
    public void theBundledGuideIsTheNMAnalystGuide() throws Exception {
        byte[] pdf = resource(GUIDE_RESOURCE);
        String text = new String(pdf, StandardCharsets.ISO_8859_1);
        assertTrue("the bundled guide is a PDF", text.startsWith("%PDF-"));
        assertTrue("the bundled guide is the NMAnalyst User Guide, not the inherited CAVER Analyst one",
                text.contains("/Title (NMAnalyst User Guide)"));
    }

    // --- the installed copy -----------------------------------------------------

    @Test
    public void aMissingCopyIsWritten() throws Exception {
        File target = new File(tmp.getRoot(), "guide.html");
        assertTrue("written", ResourceUtils.refreshResourceCopy(ResourceUtils.class, SMALL_RESOURCE, target));
        assertArrayEquals(resource(SMALL_RESOURCE), Files.readAllBytes(target.toPath()));
    }

    @Test
    public void anEmptyCopyIsRewritten() throws Exception {
        File target = tmp.newFile("guide.html");
        assertTrue("written", ResourceUtils.refreshResourceCopy(ResourceUtils.class, SMALL_RESOURCE, target));
        assertArrayEquals(resource(SMALL_RESOURCE), Files.readAllBytes(target.toPath()));
    }

    @Test
    public void aCopyLeftByAnEarlierReleaseIsReplaced() throws Exception {
        File target = tmp.newFile("guide.html");
        Files.write(target.toPath(), "the guide an earlier release installed".getBytes(StandardCharsets.UTF_8));
        assertTrue("written", ResourceUtils.refreshResourceCopy(ResourceUtils.class, SMALL_RESOURCE, target));
        assertArrayEquals(resource(SMALL_RESOURCE), Files.readAllBytes(target.toPath()));
    }

    @Test
    public void aCurrentCopyIsLeftAlone() throws Exception {
        File target = tmp.newFile("guide.html");
        Files.write(target.toPath(), resource(SMALL_RESOURCE));
        long stamp = 946684800000L; // 2000-01-01, so any rewrite would show
        assertTrue(target.setLastModified(stamp));
        assertFalse("not written", ResourceUtils.refreshResourceCopy(ResourceUtils.class, SMALL_RESOURCE, target));
        assertEquals("the identical copy was not touched", stamp, target.lastModified());
    }

    @Test
    public void aMissingResourceLeavesTheCopyAsItIs() throws Exception {
        File target = tmp.newFile("guide.html");
        byte[] before = "the guide already installed".getBytes(StandardCharsets.UTF_8);
        Files.write(target.toPath(), before);
        assertFalse("not written",
                ResourceUtils.refreshResourceCopy(ResourceUtils.class, "/resources/files/no-such-file.pdf", target));
        assertArrayEquals(before, Files.readAllBytes(target.toPath()));
    }

    @Test
    public void noTemporaryFileIsLeftBehind() throws Exception {
        File target = new File(tmp.getRoot(), "guide.html");
        ResourceUtils.refreshResourceCopy(ResourceUtils.class, SMALL_RESOURCE, target);
        String[] names = tmp.getRoot().list();
        assertNotNull(names);
        assertEquals("only the copy itself", 1, names.length);
    }
}
