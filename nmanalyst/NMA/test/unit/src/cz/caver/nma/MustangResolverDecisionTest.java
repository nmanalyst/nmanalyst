package cz.caver.nma;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * Unit tests for the two pure decisions behind
 * {@link MustangWrapper#constructMustangPath(String)}.
 * <p>
 * Both are tested as decisions rather than through the resolver itself, because the resolver
 * consults {@code InstalledFileLocator} and the filesystem — neither of which is available here,
 * and both of which would make the outcome depend on the machine the suite happens to run on.
 */
public class MustangResolverDecisionTest {

    private static final String WINDOWS_ANCHOR = "lib/mustang/windows/mustang-3.2.4";
    private static final String MAC_ANCHOR = "lib/mustang/mustang-3.2.4";
    private static final String LINUX_ANCHOR = "lib/mustang/linux/mustang-3.2.4";

    // --- mustangAnchor: which binary, if any, is bundled for this platform -----

    @Test
    public void windowsResolvesToTheWindowsSubdirectory() {
        // The cygwin DLLs live beside the binary there, so the sub-directory is load-bearing.
        assertEquals(WINDOWS_ANCHOR, MustangWrapper.mustangAnchor("windows 10"));
    }

    @Test
    public void macResolvesToTheTopLevel() {
        assertEquals(MAC_ANCHOR, MustangWrapper.mustangAnchor("mac os x"));
    }

    @Test
    public void linuxResolvesToTheLinuxSubdirectory() {
        // The Linux ELF has its own sub-directory, as the Windows binary does: the top-level file
        // is the macOS Mach-O, which a Linux run must never be handed.
        assertEquals(LINUX_ANCHOR, MustangWrapper.mustangAnchor("linux"));
    }

    @Test
    public void everyPlatformNameMapsToItsOwnBinary() {
        // The whole mapping in one place: each platform with a bundled binary gets its own path,
        // and every other platform gets null, which is what keeps the "could not be located"
        // message and its log line for them. No binary is run.
        String[][] mapping = {
            {"windows 10", WINDOWS_ANCHOR}, {"Windows 11", WINDOWS_ANCHOR},
            {"mac os x", MAC_ANCHOR}, {"Mac OS X", MAC_ANCHOR}, {"darwin", MAC_ANCHOR},
            {"linux", LINUX_ANCHOR}, {"Linux", LINUX_ANCHOR},
            {"sunos", null}, {"freebsd", null}, {null, null},
        };
        for (String[] row : mapping) {
            assertEquals("os.name " + row[0], row[1], MustangWrapper.mustangAnchor(row[0]));
        }
        assertFalse(WINDOWS_ANCHOR.equals(LINUX_ANCHOR) || MAC_ANCHOR.equals(LINUX_ANCHOR));
    }

    @Test
    public void unknownPlatformHasNoBundledBinary() {
        assertNull(MustangWrapper.mustangAnchor("sunos"));
        assertNull(MustangWrapper.mustangAnchor("freebsd"));
    }

    @Test
    public void nullOsNameIsToleratedRatherThanThrowing() {
        assertNull(MustangWrapper.mustangAnchor(null));
    }

    @Test
    public void matchingIsCaseInsensitive() {
        // os.name is lower-cased by the caller today, but the helper must not depend on that.
        assertEquals(WINDOWS_ANCHOR, MustangWrapper.mustangAnchor("Windows 11"));
        assertEquals(MAC_ANCHOR, MustangWrapper.mustangAnchor("Mac OS X"));
    }

    @Test
    public void darwinIsRecognisedAsMac() {
        assertEquals(MAC_ANCHOR, MustangWrapper.mustangAnchor("darwin"));
    }

    // --- needsExecutableBitRestore: the +x call the frozen build depends on ----

    @Test
    public void windowsNeverNeedsTheExecutableBitRestored() {
        assertFalse(MustangWrapper.needsExecutableBitRestore(true, false));
        assertFalse(MustangWrapper.needsExecutableBitRestore(true, true));
    }

    @Test
    public void nonWindowsRestoresWhenTheBitIsMissing() {
        // MEASURED: the copy inside the frozen .app is -rw-r--r--, so this is the live case on
        // every distributed macOS build, not a defensive branch.
        assertTrue(MustangWrapper.needsExecutableBitRestore(false, false));
    }

    @Test
    public void nonWindowsLeavesAnAlreadyExecutableBinaryAlone() {
        assertFalse(MustangWrapper.needsExecutableBitRestore(false, true));
    }
}
