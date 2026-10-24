package cz.caver.nma;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * The messages the core module shows when the application home directory cannot be accessed, read from the compiled
 * class that ships: they are string literals in {@code com.caversoft.core.Installer}, shown before the main window,
 * so the class's constant pool is where the shipped text can be checked.
 *
 * @author pierreb
 */
public class HomeDirectoryMessageTest {

    @Test
    public void theHomeDirectoryMessagesAreSpelledAsApproved() throws Exception {
        String constants = classText("/com/caversoft/core/Installer.class");

        assertTrue(constants.contains("The application home directory cannot be accessed.\nPlease choose a new directory."));
        assertTrue(constants.contains("No home directory was selected.\nThe application will now close."));
        assertFalse(constants.contains("direcctory"));
    }

    /** The class file's bytes as Latin-1 text: its ASCII string constants read as themselves. */
    private static String classText(String resource) throws Exception {
        try (InputStream in = HomeDirectoryMessageTest.class.getResourceAsStream(resource)) {
            assertNotNull(resource + " is not on the class path", in);
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) {
                bytes.write(buf, 0, n);
            }
            return new String(bytes.toByteArray(), StandardCharsets.ISO_8859_1);
        }
    }
}
